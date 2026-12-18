package com.github.korurg.feature.tmdb.popular

import com.github.korurg.database.TmdbPopularCacheRepository
import com.github.korurg.database.domain.POPULAR_TTL_MILLIS
import com.github.korurg.database.domain.TmdbPopularCacheRecord
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.feature.tmdb.exception.TmdbApiException
import com.github.korurg.feature.tmdb.exception.TmdbAuthException
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val logger = KotlinLogging.logger {}

/**
 * The "popular" rails of the home screen, served from a database cache.
 *
 * TMDB's popular lists move slowly and are requested on every home visit, so the list
 * is stored per media type and refreshed at most once per
 * [POPULAR_TTL_MILLIS] (three days). A failed refresh is not fatal:
 * the stale list is returned instead of an empty rail.
 *
 * The cache is keyed by language as well: TMDB localizes the titles it returns, so a
 * row fetched in English must never be shown after a switch to Russian. The first
 * visit in a new language fetches its own list and keeps it for the same TTL.
 *
 * The uncached [TmdbService.popular] stays available for anything that must see
 * today's list; [com.github.korurg.feature.tmdb.di.tmdbModule] wires it as [fetchPopular].
 */
class PopularTmdbService(
    /** The uncached source; a lambda keeps this class testable without a network. */
    private val fetchPopular: suspend (MediaType, Language) -> List<TmdbTitle>,
    private val repository: TmdbPopularCacheRepository,
    private val json: Json,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val titlesSerializer = ListSerializer(TmdbTitle.serializer())

    /**
     * The popular list of [media] in [language], from the cache when it is younger
     * than the TTL. [force] refreshes even a fresh list, for a user-requested retry.
     *
     * A failed refresh without a usable stale entry rethrows: the caller must show
     * the error and retry instead of mistaking the outage for an empty list.
     */
    suspend fun popular(media: MediaType, language: Language, force: Boolean = false): List<TmdbTitle> =
        withContext(ioDispatcher) {
            val cached = repository.find(media, language)
            if (!force && cached != null && isFresh(cached)) {
                decode(cached.payload)?.let { return@withContext it }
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
                val stale = cached?.let { decode(it.payload) }
                if (stale != null) {
                    logger.warn { "tmdb: using the stale popular list for ${media.apiValue}" }
                    return@withContext stale
                }
                throw error
            }
            return@withContext persist(media, language, fetched)
        }

    /** Drops the cached list of [media], so the next call fetches it again. */
    fun invalidate(media: MediaType) = repository.clearAll(media)

    private fun persist(media: MediaType, language: Language, titles: List<TmdbTitle>): List<TmdbTitle> {
        val payload = runCatching { json.encodeToString(titlesSerializer, titles) }
            .onFailure { logger.error(it) { "tmdb: cannot serialize the popular list" } }
            .getOrNull() ?: return titles
        repository.save(media, language, payload, System.currentTimeMillis())
        return titles
    }

    private fun decode(payload: String): List<TmdbTitle>? =
        runCatching { json.decodeFromString(titlesSerializer, payload) }
            .onFailure { logger.error(it) { "tmdb: cannot read the cached popular list" } }
            .getOrNull()

    private fun isFresh(cached: TmdbPopularCacheRecord): Boolean =
        System.currentTimeMillis() - cached.fetchedAt < POPULAR_TTL_MILLIS
}
