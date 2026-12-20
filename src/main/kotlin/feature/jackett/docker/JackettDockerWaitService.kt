package com.github.korurg.feature.jackett.docker

import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.FlareSolverrConfig
import com.github.korurg.configuration.model.FlareSolverrMode
import com.github.korurg.feature.jackett.exception.JackettDockerException
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.delay
import java.nio.file.Path

private val logger = KotlinLogging.logger {}

private const val FLARE_SOLVERR_READY_TIMEOUT_MS = 30_000L
private const val JACKETT_READY_TIMEOUT_MS = 60_000L
private const val API_KEY_TIMEOUT_MS = 30_000L
private const val API_KEY_POLL_DELAY_MILLIS = 500L
private const val READY_POLL_DELAY_MILLIS = 1_000L

/** Readiness waits and remote FlareSolverr probes for the Jackett containers. */
internal class JackettDockerWaitService(private val dependencies: JackettDockerDependenciesService) {

    suspend fun remoteFlareSolverrUrl(fs: FlareSolverrConfig): String? {
        if (!fs.enabled || fs.mode != FlareSolverrMode.REMOTE) return null
        val url = fs.url.trim().trimEnd('/')
        if (url.isBlank()) throw JackettDockerException("FlareSolverr URL is required for remote mode")
        if (!dependencies.clients.flareSolverrClient.healthy(url)) {
            throw JackettDockerException("FlareSolverr is unreachable at $url")
        }
        return url
    }

    suspend fun awaitFlareSolverr(port: Int) {
        val url = "http://127.0.0.1:$port"
        logger.debug { "jackett: waiting for FlareSolverr at $url" }
        val ready = waitFor(FLARE_SOLVERR_READY_TIMEOUT_MS) {
            dependencies.clients.flareSolverrClient.healthy(url)
        }
        if (!ready) throw JackettDockerException("FlareSolverr did not become ready at $url")
    }

    suspend fun waitUntilReady(connection: DockerJackettConnection) {
        val url = "http://127.0.0.1:${connection.port}"
        logger.debug { "jackett ${connection.id}: waiting for Jackett at $url" }
        val ready = waitFor(JACKETT_READY_TIMEOUT_MS) { dependencies.clients.nativeClient.reachable(url) }
        if (!ready) throw JackettDockerException("Jackett did not become ready at $url")
    }

    suspend fun waitForApiKey(configPath: Path): String {
        logger.debug { "jackett: waiting for ${configPath.fileName}" }
        val deadline = System.currentTimeMillis() + API_KEY_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            val key = dependencies.clients.serverConfigFile.apiKey(configPath)
            if (!key.isNullOrBlank()) return key
            delay(API_KEY_POLL_DELAY_MILLIS)
        }
        throw JackettDockerException("Jackett did not produce ${configPath.fileName}")
    }

    private suspend fun waitFor(timeoutMillis: Long, check: suspend () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            if (check()) return true
            delay(READY_POLL_DELAY_MILLIS)
        }
        return false
    }
}
