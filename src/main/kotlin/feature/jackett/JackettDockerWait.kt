package com.github.korurg.feature.jackett

import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.feature.docker.exception.DockerUnavailableException
import kotlinx.coroutines.delay
import java.nio.file.Path

internal suspend fun JackettDockerService.waitUntilReady(connection: DockerJackettConnection) {
    val url = "http://127.0.0.1:${connection.port}"
    logger.debug { "jackett ${connection.id}: waiting for Jackett at $url" }
    val ready = waitFor(JACKETT_READY_TIMEOUT_MS) { clients.nativeClient.reachable(url) }
    if (!ready) throw DockerUnavailableException("Jackett did not become ready at $url")
}

internal suspend fun JackettDockerService.waitForApiKey(configPath: Path): String {
    logger.debug { "jackett: waiting for ${configPath.fileName}" }
    val deadline = System.currentTimeMillis() + API_KEY_TIMEOUT_MS
    while (System.currentTimeMillis() < deadline) {
        val key = clients.serverConfigFile.apiKey(configPath)
        if (!key.isNullOrBlank()) return key
        delay(API_KEY_POLL_DELAY_MILLIS)
    }
    throw DockerUnavailableException("Jackett did not produce ${configPath.fileName}")
}

internal suspend fun JackettDockerService.waitFor(timeoutMillis: Long, check: suspend () -> Boolean): Boolean {
    val deadline = System.currentTimeMillis() + timeoutMillis
    while (System.currentTimeMillis() < deadline) {
        if (check()) return true
        delay(READY_POLL_DELAY_MILLIS)
    }
    return false
}

private const val JACKETT_READY_TIMEOUT_MS = 60_000L
private const val API_KEY_TIMEOUT_MS = 30_000L
private const val API_KEY_POLL_DELAY_MILLIS = 500L
private const val READY_POLL_DELAY_MILLIS = 1_000L
