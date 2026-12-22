package com.github.korurg.database

import com.github.korurg.database.domain.tmdb.TmdbPopularRecord
import com.github.korurg.database.domain.tmdb.TmdbTitleSaveRequest
import com.github.korurg.database.entity.tmdb.TmdbGenre
import com.github.korurg.database.entity.tmdb.TmdbPopular
import com.github.korurg.database.entity.tmdb.TmdbTitle
import com.github.korurg.database.entity.tmdb.TmdbTitleGenre
import com.github.korurg.database.entity.tmdb.TmdbTitleTranslation
import com.github.korurg.database.entity.tmdb.fetchedAt
import com.github.korurg.database.entity.tmdb.id
import com.github.korurg.database.entity.tmdb.language
import com.github.korurg.database.entity.tmdb.media
import com.github.korurg.database.entity.tmdb.position
import com.github.korurg.database.entity.tmdb.tmdbTitle
import com.github.korurg.database.mapper.toRecord
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.asc
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/**
 * The popular lists of each media type and language, stored as rows pointing at
 * `tmdb_title`.
 *
 * Replacing a list only touches `tmdb_popular` rows of the requested pair: titles
 * stay in `tmdb_title`, and other languages or the other media type are untouched.
 */
class TmdbPopularRepository(private val sql: KSqlClient) {
    private val titles = TmdbTitleCoreRepository(sql)

    /** Rows of the list in [language] for [media], ordered by [TmdbPopular.position]. */
    fun rows(media: MediaType, language: Language): List<TmdbPopularRecord> {
        val rows = sql.createQuery(TmdbPopular::class) {
            where(table.media eq media)
            where(table.language eq language)
            orderBy(table.position.asc())
            select(table)
        }.execute()
        if (rows.isEmpty()) return emptyList()
        val titleIds = rows.map { it.tmdbTitle.id }.distinct()
        val titles = sql.createQuery(TmdbTitle::class) {
            where(table.id valueIn titleIds)
            select(table)
        }.execute().associateBy { it.id }
        val translations = translations(titleIds, language)
        val genres = genresByTitle(titleIds)
        return rows.mapNotNull { row ->
            val title = titles[row.tmdbTitle.id] ?: return@mapNotNull null
            TmdbPopularRecord(
                titleId = title.id,
                media = row.media,
                language = row.language,
                position = row.position,
                fetchedAt = row.fetchedAt,
                title = title.toRecord(),
                translation = translations[title.id]?.toRecord(),
                genreIds = genres[title.id].orEmpty(),
            )
        }
    }

    /** Replaces the rows of [media] in [language] with [titleIds], keeping their order. */
    fun replace(media: MediaType, language: Language, titleIds: List<Long>, fetchedAt: Long) {
        sql.transaction { replaceInTransaction(media, language, titleIds, fetchedAt) }
    }

    internal fun replaceInTransaction(media: MediaType, language: Language, titleIds: List<Long>, fetchedAt: Long) {
        sql.createDelete(TmdbPopular::class) {
            where(table.media eq media)
            where(table.language eq language)
        }.execute()
        titleIds.distinct().forEachIndexed { index, titleId ->
            sql.save(
                TmdbPopular {
                    tmdbTitle { id = titleId }
                    this.media = media
                    this.language = language
                    position = index
                    this.fetchedAt = fetchedAt
                },
            )
        }
    }

    /**
     * Saves the popular list of [media] and [language] in one transaction: every summary
     * title is upserted and the list rows are replaced together.
     */
    fun savePopular(
        media: MediaType,
        language: Language,
        requests: List<TmdbTitleSaveRequest>,
        now: Long = System.currentTimeMillis(),
    ) {
        sql.transaction {
            val saved = requests.map { request -> titles.saveTitle(request, now) }
            replaceInTransaction(media, language, saved.map { it.id }, now)
        }
    }

    /** Drops every popular row of [media] in every language. */
    fun clear(media: MediaType) {
        sql.createDelete(TmdbPopular::class) {
            where(table.media eq media)
        }.execute()
    }

    private fun translations(titleIds: List<Long>, language: Language): Map<Long, TmdbTitleTranslation> {
        val languages = listOf(language, Language.FALLBACK).distinct()
        val rows = sql.createQuery(TmdbTitleTranslation::class) {
            where(table.tmdbTitle.id valueIn titleIds)
            where(table.language valueIn languages)
            select(table)
        }.execute()
        return rows.groupBy { it.tmdbTitle.id }.mapNotNull { (titleId, translations) ->
            val byLanguage = translations.associateBy { it.language }
            val text = pickTranslation(byLanguage, language) ?: return@mapNotNull null
            titleId to text
        }.toMap()
    }

    private fun genresByTitle(titleIds: List<Long>): Map<Long, List<Int>> {
        val links = sql.createQuery(TmdbTitleGenre::class) {
            where(table.tmdbTitle.id valueIn titleIds)
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyMap()
        val genres = sql.createQuery(TmdbGenre::class) {
            where(table.id valueIn links.map { it.genre.id }.distinct())
            select(table)
        }.execute().associateBy { it.id }
        return links.groupBy { it.tmdbTitle.id }.mapValues { (_, titleLinks) ->
            titleLinks.mapNotNull { link -> genres[link.genre.id]?.genreId }.distinct().sorted()
        }
    }
}
