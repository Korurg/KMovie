package com.github.korurg.feature.jackett

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.IndexerPriorityConfig
import com.github.korurg.configuration.model.JackettConnection
import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.domain.FilterOption
import com.github.korurg.feature.jackett.domain.PreparedJackett
import com.github.korurg.feature.jackett.domain.SearchFilters
import com.github.korurg.feature.jackett.domain.SearchResponse
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.jackett.domain.SearchResults
import com.github.korurg.feature.jackett.domain.SortOption
import com.github.korurg.feature.jackett.exception.JackettAllUnavailableException
import com.github.korurg.feature.jackett.exception.JackettNotConfiguredException
import com.github.korurg.shared.video.VideoQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.LinkedHashMap

class SearchService(
    private val connectionsProvider: () -> List<JackettConnection>,
    private val prepare: suspend (JackettConnection) -> PreparedJackett,
    private val fetch: suspend (PreparedJackett, String, List<String>?) -> SearchResults,
) {
    constructor(
        configuration: ConfigurationService,
        client: JackettNativeClient,
        docker: JackettDockerService,
    ) : this(
        connectionsProvider = { configuration.appConfig.jackettConfig.normalized().ordered },
        prepare = { connection ->
            when (connection) {
                is RemoteJackettInstance -> {
                    if (connection.url.isBlank() || connection.apiKey.isBlank()) {
                        throw IllegalStateException("remote Jackett is incomplete")
                    }
                    PreparedJackett(connection.url.trimEnd('/'), connection.apiKey)
                }

                is DockerJackettConnection -> docker.prepare(connection)
            }
        },
        fetch = { prepared, query, indexerIds -> client.search(prepared.url, prepared.apiKey, query, indexerIds) },
    )

    private data class CacheKey(val connections: List<JackettConnection>, val query: String) {
        override fun toString(): String = "CacheKey(query=$query)"
    }

    private data class Cached(val generation: Int, val results: SearchResults)

    private val lock = Any()
    private val cache = object : LinkedHashMap<CacheKey, Cached>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CacheKey, Cached>?) = size > 10
    }
    private val pending = mutableMapOf<CacheKey, CompletableDeferred<SearchResults>>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun search(
        query: String,
        filters: SearchFilters = SearchFilters(),
        sort: SortOption = SortOption.PEERS,
        descending: Boolean = sort.defaultDescending,
        generation: Int = 0,
    ): SearchResponse {
        val connections = connectionsProvider()
        if (connections.isEmpty()) throw JackettNotConfiguredException()
        val key = CacheKey(connections, query.trim())
        val deferred = synchronized(lock) {
            val cached = cache[key]
            if (cached != null && cached.generation >= generation) {
                return@synchronized CompletableDeferred(cached.results)
            }
            pending[key] ?: CompletableDeferred<SearchResults>().also { request ->
                pending[key] = request
                scope.launch {
                    try {
                        val response = fetchWithPriority(connections, key.query)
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

    private suspend fun fetchWithPriority(connections: List<JackettConnection>, query: String): SearchResults {
        var lastError: Throwable? = null
        var attempted = false
        for (connection in connections) {
            attempted = true
            try {
                val prepared = prepare(connection)
                return fetchWithIndexerPriority(connection, prepared, query)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        if (!attempted) throw JackettNotConfiguredException()
        throw JackettAllUnavailableException(lastError?.message)
    }

    /**
     * Without priority a single request goes to all indexers. With priority the saved
     * order is split into batches; the next batch is requested only while batches return
     * no releases.
     */
    private suspend fun fetchWithIndexerPriority(
        connection: JackettConnection,
        prepared: PreparedJackett,
        query: String,
    ): SearchResults {
        val priority = connection.indexerPriority
        if (!priority.enabled) return fetch(prepared, query, null)
        val ids = priority.order.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return fetch(prepared, query, null)
        val batchSize = IndexerPriorityConfig.normalizedBatchSize(priority.batchSize)
        val failed = mutableListOf<String>()
        for (batch in ids.chunked(batchSize)) {
            val result = fetch(prepared, query, batch)
            failed += result.failedIndexers
            if (result.items.isNotEmpty()) {
                return result.copy(failedIndexers = failed.distinct())
            }
        }
        return SearchResults(items = emptyList(), failedIndexers = failed.distinct())
    }
}

private fun categoryGroup(value: String): String {
    val number = value.toIntOrNull() ?: return value
    return if (number / 1000 in 1..8) ((number / 1000) * 1000).toString() else value
}

private fun filter(
    response: SearchResults,
    filters: SearchFilters,
    sort: SortOption,
    descending: Boolean,
): SearchResponse {
    val results = response.items
    val byCategory =
        results.filter {
            filters.category == null || it.categories.any { value -> categoryGroup(value) == filters.category }
        }
    val byVoice =
        byCategory.filter { filters.voice == null || it.audio.any { value -> value.equals(filters.voice, true) } }
    val byQuality = byVoice.filter { filters.quality == null || it.quality == filters.quality }
    val availableVoices = byCategory.flatMap { it.audio }
    val availableQualities = byVoice.map { it.quality }.toSet()
    val availableSeasons = byQuality.flatMap { it.seasons }.toSet()
    val comparator = when (sort) {
        SortOption.RECOMMENDED -> compareBy<SearchResult> { 0 }
        SortOption.PEERS -> compareBy<SearchResult> { it.seeders ?: 0L }
        SortOption.SIZE -> compareBy<SearchResult> { it.size ?: 0L }
        SortOption.QUALITY -> compareBy<SearchResult> { qualityRank(it.quality) }
    }
    return SearchResponse(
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

private fun qualityRank(quality: VideoQuality): Int = when (quality) {
    VideoQuality.UNKNOWN -> 0
    VideoQuality.P720 -> 1
    VideoQuality.P1080 -> 2
    VideoQuality.P1440 -> 3
    VideoQuality.P2160 -> 4
}
