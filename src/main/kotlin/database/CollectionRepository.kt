package com.github.korurg.database

import com.github.korurg.database.domain.application.TitleEpisodeRecord
import com.github.korurg.database.domain.application.TitleTmdbInfoRecord
import com.github.korurg.database.entity.application.Episode
import com.github.korurg.database.entity.application.Title
import com.github.korurg.database.entity.application.fetchBy
import com.github.korurg.database.entity.application.id
import com.github.korurg.database.entity.application.title
import com.github.korurg.database.mapper.toTitleEpisodeRecord
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/** Batch reads used by the collection screen to avoid per-title queries. */
class CollectionRepository(private val sql: KSqlClient) {

    /** Episodes of the listed titles, grouped by title and ordered by season and number. */
    fun episodesByTitleIds(titleIds: Collection<Long>): Map<Long, List<TitleEpisodeRecord>> {
        if (titleIds.isEmpty()) return emptyMap()
        return sql.createQuery(Episode::class) {
            where(table.title.id valueIn titleIds.distinct())
            select(table)
        }.execute().map { it.toTitleEpisodeRecord() }
            .groupBy { it.titleId }
            .mapValues { (_, rows) ->
                rows.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber ?: Int.MAX_VALUE }))
            }
    }

    /** TMDB identity, status and episode count for each linked title, keyed by title id. */
    fun tmdbInfoByTitleIds(titleIds: Collection<Long>): Map<Long, TitleTmdbInfoRecord> {
        if (titleIds.isEmpty()) return emptyMap()
        return sql.createQuery(Title::class) {
            where(table.id valueIn titleIds.distinct())
            select(
                table.fetchBy {
                    tmdbTitle { allScalarFields() }
                },
            )
        }.execute().mapNotNull { title ->
            val tmdbTitle = title.tmdbTitle ?: return@mapNotNull null
            TitleTmdbInfoRecord(
                titleId = title.id,
                tmdbId = tmdbTitle.tmdbId,
                status = tmdbTitle.status,
                numberOfEpisodes = tmdbTitle.numberOfEpisodes,
            )
        }.associateBy { it.titleId }
    }
}
