package com.github.korurg.feature.jackett.client

import com.github.korurg.feature.jackett.api.flaresolverr.FlareSolverrHealth
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

private val logger = KotlinLogging.logger {}

/** Minimal FlareSolverr health check client. */
class FlareSolverrClient(private val client: HttpClient, private val json: Json) {
    suspend fun healthy(baseUrl: String): Boolean {
        val text = try {
            client.get("${baseUrl.trimEnd('/')}/health").bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            logger.debug { "jackett: FlareSolverr health check failed" }
            return false
        }
        val health = runCatching { json.decodeFromString<FlareSolverrHealth>(text) }
            .onFailure { logger.error(it) { "jackett: cannot parse FlareSolverr health response" } }
            .getOrNull() ?: return false
        return health.status.equals("ok", ignoreCase = true)
    }
}
