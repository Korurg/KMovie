package com.github.korurg.feature.tmdb.popular

import com.github.korurg.database.TmdbPopularRepository
import com.github.korurg.database.domain.tmdb.POPULAR_TTL_MILLIS
import com.github.korurg.database.domain.tmdb.TmdbPopularRecord
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.feature.tmdb.mapper.toTitleSaveRequest
import com.github.korurg.feature.tmdb.mapper.toTmdbTitle
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.error.TmdbApiException
import com.github.korurg.shared.error.TmdbAuthException
import com.github.korurg.shared.error.TmdbUnreachableException
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * The "popular" rails of the home screen, served from `tmdb_popular`.
 *
 * TMDB's popular lists move slowly and are requested on every home visit, so the list
 * is stored per media type and language and refreshed at most once per
 * [POPULAR_TTL_MILLIS] (three days). The list is stale when any of its rows is older
 * than the TTL. A refresh upserts the TMDB titles and replaces only the rows of the
 * requested `(media, language)` pair; `tmdb_title` and other lists stay intact.
 *
 * A failed refresh is not fatal: stale rows are returned instead of an empty rail. The
 * first visit in a new language has no rows of its own, so it fetches its own list and
 * keeps it for the same TTL.
 *
 * The uncached [TmdbService.popular] stays available for anything that must see
 * today's list; [com.github.korurg.feature.tmdb.di.tmdbModule] wires it as [fetchPopular].
 */
class PopularTmdbService(
    /** The uncached source; a lambda keeps this class testable without a network. */
    private val fetchPopular: suspend (MediaType, Language) -> List<TmdbTitle>,
    private val popularRepository: TmdbPopularRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * The popular list of [media] in [language], from the database when every row is
     * younger than the TTL. [force] refreshes even a fresh list, for a user-requested
     * retry.
     *
     * A failed refresh without stored rows rethrows: the caller must show the error
     * and retry instead of mistaking the outage for an empty list.
     */
    suspend fun popular(media: MediaType, language: Language, force: Boolean = false): List<TmdbTitle> =
        withContext(ioDispatcher) {
            val stored = popularRepository.rows(media, language)
            if (!force && stored.isNotEmpty() && isFresh(stored)) {
                return@withContext stored.map { it.toTmdbTitle() }
            }
            val fetched = runCatchingCancellable { fetchPopular(media, language) }.getOrElse { error ->
                if (
                    error is TmdbUnreachableException ||
                    error is TmdbAuthException ||
                    error is TmdbApiException
                ) {
                    logger.warn(error) { "tmdb: cannot refresh the ${media.apiValue} popular list" }
                } else {
                    logger.error(error) { "tmdb: cannot refresh the ${media.apiValue} popular list" }
                }
                // Stale data beats no data: the rail stays populated while TMDB is down.
                if (stored.isNotEmpty()) {
                    logger.warn { "tmdb: using the stale popular list for ${media.apiValue}" }
                    return@withContext stored.map { it.toTmdbTitle() }
                }
                throw error
            }
            return@withContext persist(media, language, fetched)
        }

    /** Drops the stored popular rows of [media], so the next call fetches it again. */
    fun invalidate(media: MediaType) = popularRepository.clear(media)

    private fun persist(media: MediaType, language: Language, titles: List<TmdbTitle>): List<TmdbTitle> {
        val now = System.currentTimeMillis()
        runCatching {
            popularRepository.savePopular(
                media = media,
                language = language,
                requests = titles.map { title -> title.toTitleSaveRequest(language) },
                now = now,
            )
        }.onFailure { error ->
            logger.error(error) { "database: cannot save the ${media.apiValue} popular list" }
        }
        return titles
    }

    private fun isFresh(rows: List<TmdbPopularRecord>): Boolean {
        val now = System.currentTimeMillis()
        return rows.all { now - it.fetchedAt < POPULAR_TTL_MILLIS }
    }
}
