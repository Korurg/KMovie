package com.github.korurg.feature.torrserver.client

import com.github.korurg.feature.torrserver.api.request.SettingsRequest
import com.github.korurg.feature.torrserver.api.request.TorrentsRequest
import com.github.korurg.feature.torrserver.exception.TorrServerRequestException
import com.github.korurg.feature.torrserver.exception.TorrServerUnavailableException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType

private val logger = KotlinLogging.logger {}

private const val HASH_PREFIX_LENGTH = 10

internal suspend fun TorrServerClient.mutate(action: String, hash: String) = call {
    logger.debug { "torrserver: $action ${hash.take(HASH_PREFIX_LENGTH)}" }
    postTorrents(TorrentsRequest(action = action, hash = hash))
    Unit
}

internal suspend fun TorrServerClient.postTorrents(request: TorrentsRequest): String =
    client.post("$baseUrl/torrents") {
        contentType(ContentType.Application.Json)
        setBody(json.encodeToString(request))
    }.bodyAsText()

internal suspend fun TorrServerClient.postSettings(request: SettingsRequest): String =
    client.post("$baseUrl/settings") {
        contentType(ContentType.Application.Json)
        setBody(json.encodeToString(request))
    }.bodyAsText()

internal suspend fun <T> TorrServerClient.call(block: suspend () -> T): T =
    runCatchingCancellable { block() }.getOrElse { error ->
        throw errorForClientFailure(error)
    }

private fun TorrServerClient.errorForClientFailure(error: Throwable): Throwable = when (error) {
    is NotFound, is TorrServerUnavailableException, is TorrServerRequestException -> error

    is ClientRequestException -> {
        if (error.response.status == HttpStatusCode.NotFound) {
            logger.debug(error) { "torrserver: object not found" }
            NotFound(error)
        } else {
            TorrServerRequestException(
                "torrserver: ${error.response.status} on ${error.response.call.request.url}",
                error,
            )
        }
    }

    else -> {
        logger.debug(error) { "torrserver: request failed at $baseUrl" }
        TorrServerUnavailableException("torrserver is unreachable at $baseUrl", error)
    }
}
