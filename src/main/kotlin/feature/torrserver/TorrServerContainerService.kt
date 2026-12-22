package com.github.korurg.feature.torrserver

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.TorrServerConfig
import com.github.korurg.feature.docker.DockerService
import com.github.korurg.feature.docker.domain.ContainerSnapshot
import com.github.korurg.feature.torrserver.client.TorrServerClient
import com.github.korurg.feature.torrserver.domain.TorrServerContainer
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.error.DockerCommandException
import com.github.korurg.shared.error.DockerUnavailableException
import com.github.korurg.shared.error.TorrServerUnavailableException
import com.github.korurg.shared.error.findCause
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File

private val logger = KotlinLogging.logger {}

private const val PULL_LINE_MAX_LENGTH = 120
private const val READY_POLL_DELAY_MILLIS = 1_000L

/** Container lifecycle of TorrServer: creation, drift detection, image pull and readiness. */
class TorrServerContainerService(
    private val docker: DockerService,
    private val client: TorrServerClient,
    private val configuration: ConfigurationService,
    private val stateFlow: MutableStateFlow<TorrServerState>,
    private val applyLive: suspend () -> Result<Unit>,
    private val specs: TorrServerContainerSpecService,
) {
    private val config: TorrServerConfig get() = configuration.appConfig.torrServerConfig
    private val baseUrl: String get() = "http://127.0.0.1:${config.port}"

    suspend fun ensureRunning(): TorrServerState = withContext(specs.ioDispatcher) {
        runCatchingCancellable { ensureRunningInternal() }.fold(
            onSuccess = { it },
            onFailure = { error -> handleStartFailure(error) },
        )
    }

    /** Connects to an already running TorrServer when the container is not managed. */
    suspend fun attachExternal(): TorrServerState = withContext(specs.ioDispatcher) {
        preparing("torrServerConnecting")
        val version = runCatchingCancellable { client.version() }
            .onFailure { logger.debug(it) { "torrserver: cannot probe the external server at $baseUrl" } }
            .getOrNull()
        if (version.isNullOrBlank()) {
            logger.warn { "torrserver: not reachable at $baseUrl" }
            return@withContext failed("torrServerNotRunning", docker.unavailableReason()?.detail)
        }
        TorrServerState.Running(version, managed = false).also { stateFlow.value = it }
    }

    /** Recreates the container after the image, port or folders changed. */
    suspend fun restartContainer(): TorrServerState = withContext(specs.ioDispatcher) {
        if (!config.manageContainer) return@withContext attachExternal()
        logger.info { "torrserver: restarting container" }
        runCatchingCancellable {
            val snapshot = docker.inspect(TorrServerContainer.NAME)
            if (snapshot != null && TorrServerContainer.owns(snapshot)) {
                docker.remove(TorrServerContainer.NAME)
            }
        }.fold(
            onSuccess = { },
            onFailure = { error -> return@withContext handleRestartFailure(error) },
        )
        stateFlow.value = TorrServerState.Idle
        ensureRunning()
    }

    private fun handleStartFailure(error: Throwable): TorrServerState = when {
        error.findCause<TorrServerUnavailableException>() != null -> {
            logger.warn(error) { "torrserver: cannot start the server" }
            failed("torrServerStartFailed", error.message)
        }

        error.findCause<DockerUnavailableException>() != null -> {
            logger.warn(error) { "torrserver: docker is unavailable" }
            failed("dockerUnavailable", error.message)
        }

        error.findCause<DockerCommandException>() != null -> {
            logger.warn(error) { "torrserver: container command failed" }
            failed("torrServerStartFailed", error.message)
        }

        else -> throw error
    }

    private fun handleRestartFailure(error: Throwable): TorrServerState = when {
        error.findCause<DockerUnavailableException>() != null -> {
            logger.warn(error) { "torrserver: docker is unavailable" }
            failed("dockerUnavailable", error.message)
        }

        error.findCause<DockerCommandException>() != null -> {
            logger.warn(error) { "torrserver: cannot remove container" }
            failed("torrServerStartFailed", error.message)
        }

        else -> throw error
    }

    private suspend fun ensureRunningInternal(): TorrServerState {
        val cfg = config
        if (!cfg.manageContainer) return attachExternal()
        if (!docker.available()) {
            val problem = docker.unavailableReason()
            return failed(problem?.messageKey ?: "dockerUnavailable", problem?.detail)
        }
        val snapshot: ContainerSnapshot? = docker.inspect(TorrServerContainer.NAME)
        if (snapshot != null && !TorrServerContainer.owns(snapshot)) {
            logger.warn { "torrserver: container name is taken by a foreign container" }
            return failed("torrServerNameTaken")
        }
        // The port already serves another TorrServer (started by hand or by another
        // client): do not touch it and do not create ours, just connect to it.
        if (snapshot == null && client.isAvailable()) {
            val version = runCatchingCancellable { client.version() }
                .onFailure { logger.debug(it) { "torrserver: cannot read the server version" } }
                .getOrDefault("")
            logger.info { "torrserver: attached to an existing server at $baseUrl ($version)" }
            val attached = TorrServerState.Running(version, managed = false)
            stateFlow.value = attached
            return attached
        }
        if (snapshot == null || specs.drifted(snapshot, cfg)) {
            if (snapshot != null) {
                logger.info { "torrserver: recreating container" }
                preparing("torrServerRecreating")
                docker.remove(TorrServerContainer.NAME)
            } else {
                logger.info { "torrserver: creating container with image ${cfg.image}" }
            }
            ensureImage(cfg.image)
            prepareDirectories(cfg)
            preparing("torrServerStarting")
            docker.run(specs.containerSpec(cfg))
        } else if (!snapshot.running) {
            logger.info { "torrserver: starting existing container" }
            preparing("torrServerStarting")
            docker.start(TorrServerContainer.NAME)
        } else {
            // The container survived a previous run: adopt it instead of recreating.
            logger.debug { "torrserver: adopting the running container" }
            preparing("torrServerConnecting")
        }
        return waitUntilReady()
    }

    private suspend fun ensureImage(image: String) {
        if (docker.imagePresent(image)) return
        logger.info { "torrserver: pulling image $image" }
        preparing("torrServerPulling", image)
        docker.pull(image).collect { line -> preparing("torrServerPulling", line.take(PULL_LINE_MAX_LENGTH)) }
        if (!docker.imagePresent(image)) {
            throw TorrServerUnavailableException("image is still missing after pull: $image")
        }
    }

    private fun prepareDirectories(cfg: TorrServerConfig) {
        listOf(cfg.cachePath, cfg.configPath).forEach { raw ->
            val dir = File(configuration.paths.resolve(raw))
            if (!dir.exists() && !dir.mkdirs()) {
                throw TorrServerUnavailableException("cannot create directory ${dir.path}")
            }
        }
    }

    /** Waits until `/echo` returns a version. */
    private suspend fun waitUntilReady(timeoutMillis: Long = 60_000): TorrServerState {
        val startedAt = System.currentTimeMillis()
        var reportedConnecting = false
        logger.debug { "torrserver: waiting for the server at $baseUrl" }
        while (System.currentTimeMillis() - startedAt < timeoutMillis) {
            val version = runCatchingCancellable { client.version() }
                .onFailure { logger.debug(it) { "torrserver: still waiting for readiness at $baseUrl" } }
                .getOrNull()
            if (!version.isNullOrBlank()) {
                val state = TorrServerState.Running(version, managed = config.manageContainer)
                stateFlow.value = state
                logger.info { "torrserver: ready at $baseUrl (version $version, managed=${state.managed})" }
                applyLive()
                    .onFailure { logger.warn(it) { "torrserver: cannot apply settings after start" } }
                return state
            }
            if (!reportedConnecting) {
                preparing("torrServerConnecting")
                reportedConnecting = true
            }
            delay(READY_POLL_DELAY_MILLIS)
        }
        val logs = runCatchingCancellable { docker.logs(TorrServerContainer.NAME) }
            .onFailure { logger.debug(it) { "torrserver: cannot read container logs" } }
            .getOrDefault("")
        logger.warn { "torrserver did not become ready in time: $logs" }
        return failed("torrServerStartTimeout", logs.lineSequence().lastOrNull { it.isNotBlank() })
    }

    private fun preparing(key: String, detail: String? = null): TorrServerState =
        TorrServerState.Preparing(key, detail).also { stateFlow.value = it }

    private fun failed(key: String, detail: String? = null): TorrServerState =
        TorrServerState.Failed(key, detail).also { stateFlow.value = it }
}
