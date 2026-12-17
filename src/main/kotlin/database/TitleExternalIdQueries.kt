package com.github.korurg.database

import com.github.korurg.database.entity.TitleExternalId
import com.github.korurg.database.entity.externalId
import com.github.korurg.database.entity.mediaType
import com.github.korurg.database.entity.source
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.ast.expression.eq

internal fun TitleRepository.linkExternalId(
    titleId: Long,
    mediaType: MediaType,
    source: String,
    externalId: String,
    now: Long,
) {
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
