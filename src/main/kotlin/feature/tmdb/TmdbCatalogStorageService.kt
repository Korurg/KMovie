package com.github.korurg.feature.tmdb

import com.github.korurg.database.GenreRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.feature.tmdb.domain.TmdbCatalogEntry
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.feature.tmdb.mapper.genreRows
import com.github.korurg.feature.tmdb.mapper.toDetails
import com.github.korurg.feature.tmdb.mapper.toRelations
import com.github.korurg.feature.tmdb.mapper.toSeasonSaveRequests
import com.github.korurg.feature.tmdb.mapper.toTitleSaveRequest
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import io.github.oshai.kotlinlogging.KotlinLogging

private val logger = KotlinLogging.logger {}

/**
 * Reads and saves the normalized TMDB title graph.
 *
 * Database failures are logged here and turned into `null`/`false`, so the catalog
 * service can fall back to TMDB or keep serving stored details.
 */
class TmdbCatalogStorageService(private val titles: TmdbTitleRepository, private val genres: GenreRepository) {
    /** Stored details of the title in [language], or `null` when nothing is saved or the read fails. */
    fun read(type: MediaType, id: TmdbId, language: Language): TmdbCatalogEntry? = runCatching {
        val record = titles.findTitle(type, id.value) ?: return@runCatching null
        TmdbCatalogEntry(
            details = record.toDetails(
                translation = titles.translation(record.id, language),
                genres = titles.genres(record.id, language),
                relations = titles.relations(record.id),
                seasons = titles.seasons(record.id, language),
            ),
            detailsFetchedAt = record.detailsFetchedAt,
        )
    }.onFailure { error ->
        logger.error(error) { "database: cannot read TMDB details for ${type.apiValue}/${id.value}" }
    }.getOrNull()

    /** Saves the title graph in [language] at [now]; returns whether it was stored. */
    fun save(details: TmdbTitleDetails, language: Language, now: Long): Boolean = runCatching {
        val saved = titles.saveTitle(details.toTitleSaveRequest(language, detailsFetchedAt = now), now)
        titles.saveRelations(saved.id, details.toRelations(), now)
        titles.saveSeasons(saved.id, details.toSeasonSaveRequests(language), now)
        genres.saveGenreNames(language, details.genreRows())
    }.onFailure { error ->
        logger.error(error) { "database: cannot save TMDB details for ${details.type.apiValue}/${details.id.value}" }
    }.isSuccess
}
