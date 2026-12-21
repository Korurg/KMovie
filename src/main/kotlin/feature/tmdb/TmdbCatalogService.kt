package com.github.korurg.feature.tmdb

import com.github.korurg.feature.tmdb.domain.TmdbCatalogUpdate
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.feature.tmdb.exception.TmdbApiException
import com.github.korurg.feature.tmdb.exception.TmdbAuthException
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * Details of a TMDB title, read from the normalized tables first.
 *
 * An empty database is the only case that waits for TMDB: the response is saved and
 * returned. When the title is already stored, it is returned immediately and a
 * background refresh in the requested language is started when the row is still only a
 * popular/search summary or the daily refresh is due (see [TmdbCatalogRefreshService]);
 * after the refresh is saved, [updates] emits the title's key so an open card can
 * reload it. At most one background refresh per title runs at a time, so reopening a
 * card does not stack network calls.
 */
class TmdbCatalogService(
    private val storage: TmdbCatalogStorageService,
    private val fetchDetails: suspend (MediaType, TmdbId, Language) -> TmdbTitleDetails,
    private val isAvailable: () -> Boolean,
    private val refreshService: TmdbCatalogRefreshService,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _updates = MutableSharedFlow<TmdbCatalogUpdate>(extraBufferCapacity = 16)

    /** Emits the refreshed title after its background details were saved. */
    val updates: SharedFlow<TmdbCatalogUpdate> = _updates.asSharedFlow()

    /** Whether TMDB is configured and can be called for missing details and refreshes. */
    val available: Boolean get() = isAvailable()

    private val refreshLock = Any()
    private val refreshing = mutableSetOf<String>()

    /**
     * Details from the database, or a synchronous TMDB fetch when nothing is stored
     * yet. A stored title is returned at once: a summary saved from a popular list or
     * search result gets a background refresh right away, a full title gets one when
     * the daily refresh is due; after either is saved, [updates] reloads the open card.
     */
    suspend fun details(type: MediaType, id: TmdbId, language: Language): TmdbTitleDetails = withContext(ioDispatcher) {
        val stored = storage.read(type, id, language)
        if (stored != null) {
            val fetchedAt = stored.detailsFetchedAt
            if (isAvailable() && (fetchedAt == null || refreshService.isDue(fetchedAt))) {
                refreshInBackground(type, id, language)
            }
            return@withContext stored.details
        }
        if (!isAvailable()) throw TmdbAuthException()
        val fetched = fetchDetails(type, id, language)
        storage.save(fetched, language, refreshService.currentTimeMillis())
        fetched
    }

    private fun refreshInBackground(type: MediaType, id: TmdbId, language: Language) {
        val key = TmdbCatalogUpdate(type, id).key
        synchronized(refreshLock) {
            if (!refreshing.add(key)) return
        }
        scope.launch {
            var updated: TmdbCatalogUpdate? = null
            try {
                val fetched = runCatchingCancellable { fetchDetails(type, id, language) }
                    .onFailure { error -> logRefreshFailure(type, id, error) }
                    .getOrNull()
                if (fetched != null && storage.save(fetched, language, refreshService.currentTimeMillis())) {
                    updated = TmdbCatalogUpdate(type, id)
                }
            } finally {
                synchronized(refreshLock) { refreshing.remove(key) }
            }
            updated?.let { _updates.tryEmit(it) }
        }
    }

    private fun logRefreshFailure(type: MediaType, id: TmdbId, error: Throwable) {
        if (
            error is TmdbUnreachableException ||
            error is TmdbAuthException ||
            error is TmdbApiException
        ) {
            logger.warn(error) { "tmdb: cannot refresh details for ${type.apiValue}/${id.value}" }
        } else {
            logger.error(error) { "tmdb: details refresh failed for ${type.apiValue}/${id.value}" }
        }
    }
}
