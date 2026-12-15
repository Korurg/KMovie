package com.github.korurg.feature.jackett

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.domain.FilterOption
import com.github.korurg.feature.jackett.domain.SearchFilters
import com.github.korurg.feature.jackett.domain.SearchResponse
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.jackett.domain.SearchResults
import com.github.korurg.feature.jackett.domain.SortOption
import com.github.korurg.feature.jackett.exception.JackettNotConfiguredException
import com.github.korurg.shared.video.VideoQuality
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.LinkedHashMap

class SearchService(
    private val instanceProvider: () -> RemoteJackettInstance?,
    private val fetch: suspend (RemoteJackettInstance, String) -> SearchResults,
) {
    constructor(configuration: ConfigurationService, client: JackettNativeClient) : this(
        { configuration.appConfig.jackettConfig.remoteJackettInstance },
        { instance, query -> client.search(instance, query) },
    )

    private data class CacheKey(val instance: RemoteJackettInstance, val query: String) {
        /** A log line must not print the API key the instance carries. */
        override fun toString(): String = "CacheKey(query=$query)"
    }

    /** One cached answer with the refresh generation it was fetched for. */
    private data class Cached(val generation: Int, val results: SearchResults)

    private val lock = Any()
    private val cache = object : LinkedHashMap<CacheKey, Cached>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CacheKey, Cached>?) = size > 10
    }
    private val pending = mutableMapOf<CacheKey, CompletableDeferred<SearchResults>>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Runs one Jackett search, sharing in-flight requests.
     *
     * [generation] comes from the screen's refresh button and only grows. An answer
     * cached for the same generation is reused; a newer generation bypasses the cache
     * once and stores the fresh answer under it. A plain `refresh` flag would stay true
     * after the first press and keep caching disabled for the rest of the session.
     */
    suspend fun search(
        query: String,
        filters: SearchFilters = SearchFilters(),
        sort: SortOption = SortOption.PEERS,
        descending: Boolean = sort.defaultDescending,
        generation: Int = 0,
    ): SearchResponse {
        val instance = instanceProvider()
            ?.takeIf { it.url.isNotBlank() && it.apiKey.isNotBlank() }
            ?: throw JackettNotConfiguredException()
        val key = CacheKey(instance, query.trim())
        val deferred = synchronized(lock) {
            val cached = cache[key]
            if (cached != null && cached.generation >= generation) {
                return@synchronized CompletableDeferred(cached.results)
            }
            pending[key] ?: CompletableDeferred<SearchResults>().also { request ->
                pending[key] = request
                scope.launch {
                    try {
                        val response = fetch(instance, key.query)
                        synchronized(lock) {
                            if (pending[key] === request) {
                                pending.remove(key)
                                cache[key] = Cached(generation, response)
                            }
                        }
                        request.complete(response)
                    } catch (error: Throwable) {
                        synchronized(lock) {
                            if (pending[key] === request) pending.remove(key)
                        }
                        request.completeExceptionally(error)
                    }
                }
            }
        }
        return filter(deferred.await(), filters, sort, descending)
    }
}

private fun categoryGroup(value: String): String {
    val number = value.toIntOrNull() ?: return value
    return if (number / 1000 in 1..8) ((number / 1000) * 1000).toString() else value
}

private fun filter(response: SearchResults, filters: SearchFilters, sort: SortOption, descending: Boolean): SearchResponse {
    val results = response.items
    val byCategory = results.filter { filters.category == null || it.categories.any { value -> categoryGroup(value) == filters.category } }
    val byVoice = byCategory.filter { filters.voice == null || it.audio.any { value -> value.equals(filters.voice, true) } }
    val byQuality = byVoice.filter { filters.quality == null || it.quality == filters.quality }
    val availableVoices = byCategory.flatMap { it.audio }
    val availableQualities = byVoice.map { it.quality }.toSet()
    val availableSeasons = byQuality.flatMap { it.seasons }.toSet()
    val comparator = when (sort) {
        // The ranking service orders this option against the live profile after the
        // page arrives; a stable no-op keeps the raw list until then.
        SortOption.RECOMMENDED -> compareBy<SearchResult> { 0 }
        SortOption.PEERS -> compareBy<SearchResult> { it.seeders ?: 0L }
        SortOption.SIZE -> compareBy { it.size ?: 0L }
        SortOption.QUALITY -> compareBy { qualityRank(it.quality) }
    }
    return SearchResponse(
        // A release without season metadata might still be the right season; the
        // ranking prefers a confirmed match instead of dropping unknown releases.
        items = byQuality.filter { filters.season == null || it.seasons.isEmpty() || filters.season in it.seasons }
            .sortedWith(if (descending) comparator.reversed() else comparator),
        categories = results.flatMap { it.categories }.map(::categoryGroup).distinct().sorted()
            .map { FilterOption(it, true) },
        voices = results.flatMapTo(sortedSetOf(String.CASE_INSENSITIVE_ORDER)) { it.audio }
            .filter { it.isNotBlank() }.sorted()
            .map { voice -> FilterOption(voice, availableVoices.any { it.equals(voice, true) }) },
        qualities = VideoQuality.entries.filter { it != VideoQuality.UNKNOWN }
            .map { FilterOption(it, it in availableQualities) },
        seasons = results.flatMap { it.seasons }.filter { it > 0 }.distinct().sorted()
            .map { FilterOption(it, it in availableSeasons) },
        failedIndexers = response.failedIndexers,
        totalResults = results.size,
    )
}

/** Sort rank of a quality: [VideoQuality.UNKNOWN] is below 720p, not above 2160p. */
private fun qualityRank(quality: VideoQuality): Int = when (quality) {
    VideoQuality.UNKNOWN -> 0
    VideoQuality.P720 -> 1
    VideoQuality.P1080 -> 2
    VideoQuality.P1440 -> 3
    VideoQuality.P2160 -> 4
}
