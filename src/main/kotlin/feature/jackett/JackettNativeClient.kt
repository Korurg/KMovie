package com.github.korurg.feature.jackett

import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.api.native.NativeIndexer
import com.github.korurg.feature.jackett.api.native.NativeSearchResponse
import com.github.korurg.feature.jackett.domain.SearchResults
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json

/**
 * Jackett's JSON search endpoint.
 *
 * Transport only: the response is decoded into the native DTOs and mapped by
 * [toSearchResult], so nothing about Jackett's wire format leaks past this class.
 */
class JackettNativeClient(private val client: HttpClient, private val json: Json) {
    suspend fun search(instance: RemoteJackettInstance, query: String): SearchResults {
        val response = client.get("${instance.url.trimEnd('/')}/api/v2.0/indexers/all/results") {
            parameter("apikey", instance.apiKey)
            parameter("query", query)
        }
        val root = json.decodeFromString<NativeSearchResponse>(response.bodyAsText())
        return SearchResults(
            items = root.results.map { it.toSearchResult() },
            failedIndexers = root.indexers.orEmpty().mapNotNull { it.takeIf(NativeIndexer::failed)?.name.orEmpty() },
        )
    }
}

/** An indexer that reported an error or a non-`ok` status for this search. */
private fun NativeIndexer.failed(): Boolean {
    val status = status?.takeIf { it.isNotBlank() }
    return !error.isNullOrBlank() || (status != null && status != "2" && !status.equals("ok", true))
}
