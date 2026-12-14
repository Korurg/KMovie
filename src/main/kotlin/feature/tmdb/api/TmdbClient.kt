package com.github.korurg.feature.tmdb.api

import com.github.korurg.feature.tmdb.api.response.PagedResponse
import com.github.korurg.feature.tmdb.api.response.RawConfiguration
import com.github.korurg.feature.tmdb.api.response.RawError
import com.github.korurg.feature.tmdb.api.response.RawGenre
import com.github.korurg.feature.tmdb.api.response.RawGenreList
import com.github.korurg.feature.tmdb.api.response.RawSeasonDetails
import com.github.korurg.feature.tmdb.api.response.RawTitle
import com.github.korurg.feature.tmdb.api.response.RawTitleDetails
import com.github.korurg.feature.tmdb.exception.TmdbApiException
import com.github.korurg.feature.tmdb.exception.TmdbAuthException
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.io.IOException
import kotlinx.serialization.json.Json

private val logger = KotlinLogging.logger {}

/**
 * TMDB v3 REST client.
 *
 * Two authentication shapes are supported, because TMDB issues both and people paste
 * whichever they have: a v3 API key goes in the `api_key` query parameter, a v4 read
 * access token goes as a bearer header. A JWT always contains dots, which is what
 * the check relies on.
 *
 * Failures are split into "TMDB said no" ([TmdbAuthException], a wrong key) and
 * "TMDB could not be reached" ([TmdbUnreachableException]): the settings screen shows
 * the two differently, and the second is how a blocked network surfaces.
 */
class TmdbClient(
    private val client: HttpClient,
    private val json: Json,
    private val baseUrl: String = DEFAULT_BASE_URL,
) {
    /** Answers with the image configuration; the cheapest "are we connected" call. */
    suspend fun configuration(apiKey: String): RawConfiguration = get(apiKey, "/configuration", RawConfiguration.serializer())

    suspend fun genres(apiKey: String, type: String, language: String): List<RawGenre> = get(apiKey, "/genre/$type/list", RawGenreList.serializer(), language = language).genres

    suspend fun popular(
        apiKey: String,
        type: String,
        language: String,
        page: Int = 1,
    ): PagedResponse<RawTitle> = get(apiKey, "/$type/popular", PagedResponse.serializer(RawTitle.serializer()), language, page)

    suspend fun search(
        apiKey: String,
        query: String,
        language: String,
        page: Int = 1,
        includeAdult: Boolean = false,
    ): PagedResponse<RawTitle> = get(
        apiKey,
        "/search/multi",
        PagedResponse.serializer(RawTitle.serializer()),
        language = language,
        page = page,
        extra = {
            parameter("query", query)
            parameter("include_adult", includeAdult)
        },
    )

    suspend fun details(
        apiKey: String,
        type: String,
        id: Long,
        language: String,
    ): RawTitleDetails = get(
        apiKey,
        "/$type/$id",
        RawTitleDetails.serializer(),
        language = language,
        extra = { parameter("append_to_response", "credits,external_ids") },
    )

    /**
     * One season's episodes: the only endpoint that returns their names.
     *
     * The title's own `seasons` array carries a count but not the episodes, so the
     * series block asks per season — one call, cached in the database afterwards.
     */
    suspend fun season(
        apiKey: String,
        id: Long,
        seasonNumber: Int,
        language: String,
    ): RawSeasonDetails = get(
        apiKey,
        "/tv/$id/season/$seasonNumber",
        RawSeasonDetails.serializer(),
        language = language,
    )

    /**
     * Distinguishes a reachable API from a blocked or absent network and from a
     * rejected key, which the settings screen shows differently.
     */
    suspend fun probe(apiKey: String): TmdbProbe = try {
        configuration(apiKey)
        TmdbProbe.Connected
    } catch (_: TmdbAuthException) {
        TmdbProbe.Unauthorized
    } catch (e: TmdbUnreachableException) {
        TmdbProbe.Unreachable(e.message)
    }

    private suspend fun <T> get(
        apiKey: String,
        path: String,
        deserializer: kotlinx.serialization.DeserializationStrategy<T>,
        language: String? = null,
        page: Int = 1,
        extra: (io.ktor.client.request.HttpRequestBuilder.() -> Unit)? = null,
    ): T {
        val body = try {
            client.get("${baseUrl.trimEnd('/')}$path") {
                if (apiKey.isBearerToken()) {
                    header(HttpHeaders.Authorization, "Bearer $apiKey")
                } else {
                    parameter("api_key", apiKey)
                }
                language?.let { parameter("language", it) }
                if (page > 1) parameter("page", page)
                extra?.invoke(this)
            }.bodyAsText()
        } catch (e: ClientRequestException) {
            if (e.response.status == HttpStatusCode.Unauthorized) throw TmdbAuthException()
            throw TmdbApiException(e.response.status.value, describe(e.response.bodyAsText()))
        } catch (e: ServerResponseException) {
            throw TmdbApiException(e.response.status.value, describe(e.response.bodyAsText()))
        } catch (e: HttpRequestTimeoutException) {
            throw TmdbUnreachableException(e.message ?: "timeout")
        } catch (e: ConnectTimeoutException) {
            throw TmdbUnreachableException(e.message ?: "connect timeout")
        } catch (e: SocketTimeoutException) {
            throw TmdbUnreachableException(e.message ?: "socket timeout")
        } catch (e: IOException) {
            throw TmdbUnreachableException(e.message ?: e::class.simpleName)
        } catch (e: Exception) {
            // An HTML page instead of JSON, a reset connection, a TLS failure: all of
            // these are "TMDB did not answer" rather than "TMDB rejected the request".
            logger.warn(e) { "tmdb: request to $path failed" }
            throw TmdbUnreachableException(e.message ?: e::class.simpleName)
        }
        return try {
            json.decodeFromString(deserializer, body)
        } catch (e: Exception) {
            logger.warn(e) { "tmdb: cannot parse $path" }
            throw TmdbUnreachableException("unexpected response")
        }
    }

    private fun describe(body: String): String? = runCatching { json.decodeFromString(RawError.serializer(), body).statusMessage }.getOrNull()

    companion object {
        const val DEFAULT_BASE_URL = "https://api.themoviedb.org/3"
        const val IMAGE_BASE_URL = "https://image.tmdb.org/t/p"

        /** v4 tokens are JWTs; v3 keys are 32 hex characters. */
        private fun String.isBearerToken(): Boolean = contains('.')
    }
}
