package com.github.korurg.database

import com.github.korurg.database.domain.TitleRecord
import com.github.korurg.database.entity.Title
import com.github.korurg.database.entity.TitleOrigin
import com.github.korurg.database.entity.fetchBy
import com.github.korurg.database.entity.id
import com.github.korurg.database.entity.mediaType
import com.github.korurg.database.entity.nameKey
import com.github.korurg.database.entity.releaseYear
import com.github.korurg.database.entity.tmdbTitle
import com.github.korurg.database.entity.tmdbTitleId
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/** Title entity queries and TMDB identity helpers. */
internal class TitleCoreStore(private val sql: KSqlClient) {
    private val tmdbTitles = TmdbTitleStore(sql)

    fun attachTmdbIdInTransaction(title: TitleRecord, tmdbId: Long): TitleRecord {
        val now = System.currentTimeMillis()
        val tmdbTitle = tmdbTitles.ensureTitle(title.mediaType, tmdbId, now)
        val existing = checkNotNull(titleEntity(title.id)) { "title ${title.id} not found" }
        val draft = Title {
            id = existing.id
            mediaType = existing.mediaType
            origin = TitleOrigin.TMDB
            nameKey = existing.nameKey
            releaseYear = existing.releaseYear
            fallbackName = existing.fallbackName
            tmdbTitle { id = tmdbTitle.id }
            createdAt = existing.createdAt
            updatedAt = now
        }
        sql.saveOrInsert(existing, draft)
        return record(checkNotNull(titleEntity(title.id)))
    }

    fun titleEntityByTmdb(tmdbTitleId: Long): Title? = sql.createQuery(Title::class) {
        where(table.tmdbTitleId eq tmdbTitleId)
        select(
            table.fetchBy {
                allScalarFields()
                tmdbTitle { allScalarFields() }
            },
        )
    }.fetchOneOrNull()

    fun titleEntityByTmdb(mediaType: MediaType, tmdbId: Long): Title? {
        val tmdbTitle = tmdbTitles.titleEntity(mediaType, tmdbId) ?: return null
        return titleEntityByTmdb(tmdbTitle.id)
    }

    fun titleEntity(id: Long): Title? = sql.createQuery(Title::class) {
        where(table.id eq id)
        select(
            table.fetchBy {
                allScalarFields()
                tmdbTitle { allScalarFields() }
            },
        )
    }.fetchOneOrNull()

    fun titleEntityByNameKey(mediaType: MediaType, name: String, year: Int?): Title? = sql.createQuery(Title::class) {
        where(table.mediaType eq mediaType)
        where(table.nameKey eq TitleKeys.nameKey(name))
        year?.let { where(table.releaseYear eq it) }
        select(
            table.fetchBy {
                allScalarFields()
                tmdbTitle { allScalarFields() }
            },
        )
    }.fetchOneOrNull()

    fun linkedTmdbId(titleId: Long): Long? = titleEntity(titleId)?.tmdbTitle?.tmdbId

    fun record(title: Title): TitleRecord = records(listOf(title)).single()

    fun records(titles: Collection<Title>): List<TitleRecord> {
        if (titles.isEmpty()) return emptyList()
        val ids = titles.map { it.id }.distinct()
        val loaded = sql.createQuery(Title::class) {
            where(table.id valueIn ids)
            select(
                table.fetchBy {
                    allScalarFields()
                    tmdbTitle { allScalarFields() }
                },
            )
        }.execute().associateBy { it.id }
        return titles.map { title ->
            val current = loaded[title.id] ?: title
            current.toRecord(current.tmdbTitle)
        }
    }
}
