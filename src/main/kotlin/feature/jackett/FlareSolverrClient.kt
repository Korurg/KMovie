package com.github.korurg.feature.jackett

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Minimal FlareSolverr health check client. */
class FlareSolverrClient(private val client: HttpClient, private val json: Json) {
    suspend fun healthy(baseUrl: String): Boolean = try {
        val text = client.get("${baseUrl.trimEnd('/')}/health").bodyAsText()
        val status = json.parseToJsonElement(text).jsonObject["status"]?.jsonPrimitive?.content
        status.equals("ok", ignoreCase = true)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        logger.debug { "jackett: FlareSolverr health check failed" }
        false
    }
}
