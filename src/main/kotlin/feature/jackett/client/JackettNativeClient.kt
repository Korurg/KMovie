package com.github.korurg.feature.jackett.client

import com.github.korurg.feature.jackett.api.native.NativeIndexer
import com.github.korurg.feature.jackett.api.native.NativeSearchResponse
import com.github.korurg.feature.jackett.domain.JackettIndexerInfo
import com.github.korurg.feature.jackett.domain.SearchResults
import com.github.korurg.feature.jackett.mapper.toSearchResult
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

private const val MIN_SUCCESS_STATUS = 200
private const val MAX_SUCCESS_STATUS = 399

private val logger = KotlinLogging.logger {}

/**
 * Jackett's JSON search endpoint.
 *
 * Transport only: the response is decoded into the native DTOs and mapped by
 * [toSearchResult], so nothing about Jackett's wire format leaks past this class.
 */
class JackettNativeClient(private val client: HttpClient, private val json: Json) {
    suspend fun search(
        baseUrl: String,
        apiKey: String,
        query: String,
        indexerIds: List<String>? = null,
    ): SearchResults {
        val response = client.get("${baseUrl.trimEnd('/')}/api/v2.0/indexers/all/results") {
            parameter("apikey", apiKey)
            parameter("query", query)
            if (!indexerIds.isNullOrEmpty()) {
                parameter("Tracker[]", indexerIds.joinToString(","))
            }
            // A search across every indexer can take well over a minute (slow/blocked
            // trackers time out inside Jackett), longer than the default HTTP timeout.
            timeout {
                requestTimeoutMillis = SEARCH_REQUEST_TIMEOUT_MILLIS
                socketTimeoutMillis = SEARCH_REQUEST_TIMEOUT_MILLIS
            }
        }
        val root = json.decodeFromString<NativeSearchResponse>(response.bodyAsText())
        return SearchResults(
            items = root.results.map { it.toSearchResult() },
            failedIndexers = root.indexers.orEmpty().mapNotNull { it.takeIf(NativeIndexer::failed)?.name.orEmpty() },
        )
    }

    /** Lists configured indexers (id, title, type) through the Torznab `t=indexers` endpoint. */
    suspend fun indexers(baseUrl: String, apiKey: String): List<JackettIndexerInfo> {
        val text = client.get("${baseUrl.trimEnd('/')}/api/v2.0/indexers/all/results/torznab/api") {
            parameter("apikey", apiKey)
            parameter("t", "indexers")
            parameter("configured", "true")
            timeout {
                requestTimeoutMillis = INDEXERS_REQUEST_TIMEOUT_MILLIS
                socketTimeoutMillis = INDEXERS_REQUEST_TIMEOUT_MILLIS
            }
        }.bodyAsText()
        return JackettIndexersParser.parse(text)
    }

    /** Checks that Jackett accepts [apiKey], without running a search across the user's indexers. */
    suspend fun apiKeyValid(baseUrl: String, apiKey: String): Boolean = try {
        val text = client.get("${baseUrl.trimEnd('/')}/api/v2.0/indexers/all/results/torznab/api") {
            parameter("apikey", apiKey)
            parameter("t", "caps")
        }.bodyAsText()
        return JackettCapsParser.acceptsApiKey(text)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        logger.debug { "jackett: API key check failed" }
        false
    }

    /**
     * Checks that Jackett answers HTTP. The server root redirects to the cookie login
     * flow and ends in 400 "Cookies required", so readiness uses the anonymous
     * `/health` endpoint instead.
     */
    suspend fun reachable(baseUrl: String): Boolean = try {
        val response = client.get("${baseUrl.trimEnd('/')}/health")
        response.status.value in MIN_SUCCESS_STATUS..MAX_SUCCESS_STATUS && response.bodyAsText().isNotEmpty()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        logger.debug { "jackett: health check failed" }
        false
    }

    companion object {
        /** Jackett's "all indexers" search may wait on slow trackers for minutes. */
        const val SEARCH_REQUEST_TIMEOUT_MILLIS = 300_000L

        /** Indexers request timeout millis. */
        const val INDEXERS_REQUEST_TIMEOUT_MILLIS = 30_000L
    }
}

/** An indexer that reported an error or a non-`ok` status for this search. */
private fun NativeIndexer.failed(): Boolean {
    val status = status?.takeIf { it.isNotBlank() }
    return !error.isNullOrBlank() || (status != null && status != "2" && !status.equals("ok", true))
}
