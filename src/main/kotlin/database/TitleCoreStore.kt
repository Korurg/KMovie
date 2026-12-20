package com.github.korurg.database

import com.github.korurg.database.domain.TitleRecord
import com.github.korurg.database.entity.Title
import com.github.korurg.database.entity.TitleExternalId
import com.github.korurg.database.entity.TitleOrigin
import com.github.korurg.database.entity.externalId
import com.github.korurg.database.entity.id
import com.github.korurg.database.entity.mediaType
import com.github.korurg.database.entity.source
import com.github.korurg.database.entity.title
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.eq

/** Title entity queries and TMDB identity helpers. */
internal class TitleCoreStore(private val sql: KSqlClient) {

    fun attachTmdbIdInTransaction(title: TitleRecord, tmdbId: Long): TitleRecord {
        val now = System.currentTimeMillis()
        linkExternalId(title.id, title.mediaType, TitleKeys.EXTERNAL_SOURCE_TMDB, tmdbId.toString(), now)
        val saved = sql.save(
            Title {
                id = title.id
                origin = TitleOrigin.TMDB
                updatedAt = now
            },
        ).modifiedEntity
        // `save` answers an id-only draft; the record needs the whole row.
        return checkNotNull(titleEntity(saved.id)).toRecord()
    }

    fun titleEntityByExternalId(mediaType: MediaType, externalId: String): Title? {
        val link = sql.createQuery(TitleExternalId::class) {
            where(table.source eq TitleKeys.EXTERNAL_SOURCE_TMDB)
            where(table.mediaType eq mediaType)
            where(table.externalId eq externalId)
            select(table)
        }.fetchOneOrNull() ?: return null
        return titleEntity(link.title.id)
    }

    fun titleEntity(id: Long): Title? = sql.createQuery(Title::class) {
        where(table.id eq id)
        select(table)
    }.fetchOneOrNull()

    fun linkExternalId(titleId: Long, mediaType: MediaType, source: String, externalId: String, now: Long) {
        val exists = sql.createQuery(TitleExternalId::class) {
            where(table.source eq source)
            where(table.mediaType eq mediaType)
            where(table.externalId eq externalId)
            select(table)
        }.fetchOneOrNull()
        if (exists != null) {
            if (exists.title.id != titleId) {
                // Same TMDB id can only belong to one row: the newer binding wins and
                // the old one is dropped, which is what a manual merge ends up doing.
                sql.deleteById(TitleExternalId::class, exists.id)
            } else {
                return
            }
        }
        sql.save(
            TitleExternalId {
                title { id = titleId }
                this.source = source
                this.mediaType = mediaType
                this.externalId = externalId
                createdAt = now
            },
        )
    }
}
