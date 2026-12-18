package com.github.korurg.feature.title

import com.github.korurg.database.TitleRepository
import com.github.korurg.database.domain.TitleRecord
import com.github.korurg.database.domain.TitleSaveRequest
import com.github.korurg.database.domain.TitleTranslation
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import io.github.oshai.kotlinlogging.KotlinLogging

private val logger = KotlinLogging.logger {}

/**
 * Matches a release-born title to its TMDB entry.
 *
 * Only a confident match is attached automatically: the type must agree, and the name
 * must match exactly — with the year when the entry point knows it, or when the
 * candidate list is ambiguous. Grabbing the first result used to pin wrong metadata (a
 * remake, a different year, or a series for a film with the same name) onto the row
 * permanently.
 */
class TmdbTitleMatcher(
    private val titles: TitleRepository,
    private val tmdb: TmdbService,
    private val language: () -> Language,
) {
    /**
     * The best catalog match for a card entry point, searched by its name.
     *
     * A result of another type is never a confident match: a film and a series can
     * share a name and the card would mix the two.
     */
    suspend fun find(target: TitleTarget): TmdbTitle? {
        val name = target.name.takeIf { it.isNotBlank() } ?: return null
        if (!tmdb.available) return null
        val results = runCatchingCancellable { tmdb.search(name) }
            .onFailure { error ->
                if (error is TmdbUnreachableException) {
                    logger.warn(error) { "tmdb: cannot search for a title match" }
                } else {
                    logger.error(error) { "tmdb: title match search failed unexpectedly" }
                }
            }
            .getOrNull()
            .orEmpty()
        return choose(name, target.type, target.year, results)
    }

    /**
     * Remembers a performed match: the stored title gains its TMDB id and the basic
     * fields, so the next open is a single lookup and the poster survives a restart.
     */
    fun attach(row: TitleRecord, found: TmdbTitle) {
        runCatching {
            titles.attachTmdbId(row, found.id.value)
            titles.saveTitle(
                TitleSaveRequest(
                    mediaType = found.type,
                    tmdbId = found.id.value,
                    translation = TitleTranslation(
                        language = language(),
                        title = found.title,
                        originalTitle = found.originalTitle,
                        overview = found.overview.takeIf { it.isNotBlank() },
                    ),
                    posterPath = found.posterPath,
                    backdropPath = found.backdropPath,
                    releaseYear = found.releaseYear,
                    voteAverage = found.voteAverage,
                ),
            )
        }.onFailure { logger.error(it) { "database: cannot save the TMDB match" } }
    }
}

/**
 * The candidate a search result list confidently identifies, or `null`.
 *
 * Pure on purpose: the matcher is the one place where accepting "the first result" used
 * to attach a remake or a film to a series, and this is what a test pins.
 */
internal fun choose(name: String, type: MediaType, year: Int?, results: List<TmdbTitle>): TmdbTitle? {
    if (results.isEmpty()) return null
    // A result of another type is never a confident match: a film and a series can
    // share a name and the card would mix the two.
    val sameType = results.filter { it.type == type }
    if (sameType.isEmpty()) return null
    val exactName = sameType.filter { it.title.equals(name, ignoreCase = true) }
    val pool = exactName.ifEmpty { sameType }
    if (year != null) {
        return pool.firstOrNull { it.releaseYear == year }
    }
    // No year to disambiguate: only an unambiguous answer counts.
    return pool.singleOrNull()
}
