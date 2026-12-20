package com.github.korurg.feature.tmdb.client

import com.github.korurg.feature.tmdb.api.TmdbGetRequest
import com.github.korurg.feature.tmdb.api.TmdbProbe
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
import com.github.korurg.shared.coroutines.runCatchingCancellable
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
    suspend fun configuration(apiKey: String): RawConfiguration =
        get(TmdbGetRequest(apiKey, "/configuration", RawConfiguration.serializer()))

    suspend fun genres(apiKey: String, type: String, language: String): List<RawGenre> = get<RawGenreList>(
        TmdbGetRequest(
            apiKey = apiKey,
            path = "/genre/$type/list",
            deserializer = RawGenreList.serializer(),
            language = language,
        ),
    ).genres

    suspend fun popular(apiKey: String, type: String, language: String, page: Int = 1): PagedResponse<RawTitle> = get(
        TmdbGetRequest(
            apiKey = apiKey,
            path = "/$type/popular",
            deserializer = PagedResponse.serializer(RawTitle.serializer()),
            language = language,
            page = page,
        ),
    )

    suspend fun search(
        apiKey: String,
        query: String,
        language: String,
        page: Int = 1,
        includeAdult: Boolean = false,
    ): PagedResponse<RawTitle> = get(
        TmdbGetRequest(
            apiKey = apiKey,
            path = "/search/multi",
            deserializer = PagedResponse.serializer(RawTitle.serializer()),
            language = language,
            page = page,
            extra = {
                parameter("query", query)
                parameter("include_adult", includeAdult)
            },
        ),
    )

    suspend fun details(apiKey: String, type: String, id: Long, language: String): RawTitleDetails = get(
        TmdbGetRequest(
            apiKey = apiKey,
            path = "/$type/$id",
            deserializer = RawTitleDetails.serializer(),
            language = language,
            extra = { parameter("append_to_response", "credits,external_ids") },
        ),
    )

    /**
     * One season's episodes: the only endpoint that returns their names.
     *
     * The title's own `seasons` array carries a count but not the episodes, so the
     * series block asks per season — one call, cached in the database afterwards.
     */
    suspend fun season(apiKey: String, id: Long, seasonNumber: Int, language: String): RawSeasonDetails = get(
        TmdbGetRequest(
            apiKey = apiKey,
            path = "/tv/$id/season/$seasonNumber",
            deserializer = RawSeasonDetails.serializer(),
            language = language,
        ),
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

    private suspend fun <T> get(request: TmdbGetRequest<T>): T {
        val body = runCatchingCancellable {
            client.get("${baseUrl.trimEnd('/')}${request.path}") {
                if (request.apiKey.isBearerToken()) {
                    header(HttpHeaders.Authorization, "Bearer ${request.apiKey}")
                } else {
                    parameter("api_key", request.apiKey)
                }
                request.language?.let { parameter("language", it) }
                if (request.page > 1) parameter("page", request.page)
                request.extra?.invoke(this)
            }.bodyAsText()
        }.getOrElse { error ->
            throw mapRequestFailure(error, request.path)
        }
        return runCatching { json.decodeFromString(request.deserializer, body) }.getOrElse { error ->
            logger.error(error) { "tmdb: cannot parse ${request.path}" }
            throw TmdbUnreachableException("unexpected response", error)
        }
    }

    private suspend fun mapRequestFailure(error: Throwable, path: String): Throwable {
        // Ktor exceptions carry the full request URL in their message, and a v3 key
        // travels in the `api_key` query parameter: only a stack trace without the
        // original message is kept as the cause.
        val cause = RuntimeException("${error::class.simpleName} on $path", null).apply {
            stackTrace = error.stackTrace
        }
        return when (error) {
            is ClientRequestException -> {
                val status = error.response.status
                if (status == HttpStatusCode.Unauthorized) {
                    logger.warn { "tmdb: key rejected for $path" }
                    TmdbAuthException(cause)
                } else {
                    logger.warn { "tmdb: request to $path rejected with ${status.value}" }
                    TmdbApiException(status.value, describe(error.response.bodyAsText()), cause)
                }
            }

            is ServerResponseException -> {
                val status = error.response.status
                logger.warn { "tmdb: server answered ${status.value} for $path" }
                TmdbApiException(status.value, describe(error.response.bodyAsText()), cause)
            }

            is HttpRequestTimeoutException -> {
                logger.warn { "tmdb: request to $path timed out" }
                TmdbUnreachableException("timeout", cause)
            }

            is ConnectTimeoutException -> {
                logger.warn { "tmdb: connection timed out for $path" }
                TmdbUnreachableException("connect timeout", cause)
            }

            is SocketTimeoutException -> {
                logger.warn { "tmdb: socket timed out for $path" }
                TmdbUnreachableException("socket timeout", cause)
            }

            is IOException -> {
                val detail = error::class.simpleName ?: "network error"
                logger.warn { "tmdb: network error for $path ($detail)" }
                TmdbUnreachableException(detail, cause)
            }

            else -> {
                // An HTML page instead of JSON, a reset connection, a TLS failure: all of
                // these are "TMDB did not answer" rather than "TMDB rejected the request".
                val detail = error::class.simpleName ?: "unexpected failure"
                logger.warn { "tmdb: request to $path failed ($detail)" }
                TmdbUnreachableException(detail, cause)
            }
        }
    }

    private fun describe(body: String): String? =
        runCatching { json.decodeFromString(RawError.serializer(), body).statusMessage }
            .onFailure { logger.debug(it) { "tmdb: cannot parse the error response" } }
            .getOrNull()

    companion object {
        /** Default base URL. */
        const val DEFAULT_BASE_URL = "https://api.themoviedb.org/3"

        /** Image base URL. */
        const val IMAGE_BASE_URL = "https://image.tmdb.org/t/p"

        /** v4 tokens are JWTs; v3 keys are 32 hex characters. */
        private fun String.isBearerToken(): Boolean = contains('.')
    }
}
