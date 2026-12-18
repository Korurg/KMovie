package com.github.korurg.feature.torrserver

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.TorrServerConfig
import com.github.korurg.feature.docker.DockerCli
import com.github.korurg.feature.docker.exception.DockerCommandException
import com.github.korurg.feature.docker.exception.DockerUnavailableException
import com.github.korurg.feature.docker.remove
import com.github.korurg.feature.docker.run
import com.github.korurg.feature.docker.start
import com.github.korurg.feature.docker.stop
import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.feature.torrserver.client.TorrServerClient
import com.github.korurg.feature.torrserver.domain.StorageInfo
import com.github.korurg.feature.torrserver.domain.TorrServerContainer
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.feature.torrserver.domain.desiredServerSettings
import com.github.korurg.feature.torrserver.exception.TorrServerUnavailableException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.nio.file.FileStore
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicBoolean

private val logger = KotlinLogging.logger {}

/**
 * Lifecycle of TorrServer: the container (when `manageContainer`) and the
 * server settings applied over REST.
 *
 * Rules that the whole design rests on:
 * - Docker arguments go as a list, never through a shell;
 * - a foreign container with our name is never touched (checked by `kmovie.managed`);
 * - `--restart no`, otherwise the daemon brings TorrServer up without kmovie;
 * - settings are read-modify-write and only when they differ, because applying
 *   them recreates the BT client and interrupts active streams.
 */
class TorrServerService(
    internal val docker: DockerCli,
    internal val client: TorrServerClient,
    internal val configuration: ConfigurationService,
    internal val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    internal val stateFlow = MutableStateFlow<TorrServerState>(TorrServerState.Idle)

    /** Current state. */
    val state: StateFlow<TorrServerState> = stateFlow.asStateFlow()

    /** Guards against a double stop: both Main and the shutdown hook may fire. */
    private val stopped = AtomicBoolean(false)

    /** Config. */
    val config: TorrServerConfig get() = configuration.appConfig.torrServerConfig

    /** Base URL. */
    val baseUrl: String get() = "http://127.0.0.1:${config.port}"

    /** Starts the server on application startup; called from Main. */
    fun startInBackground() {
        scope.launch(ioDispatcher) {
            runCatchingCancellable { ensureRunning() }
                .onFailure {
                    logStartupFailure(it)
                    // A failed start must be visible: leaving the previous Preparing
                    // state on screen says "still starting" forever.
                    if (stateFlow.value !is TorrServerState.Failed) {
                        failed("torrServerStartFailed", it.message)
                    }
                }
        }
    }

    /**
     * Stops the container on any process exit: a regular window close as well as
     * SIGTERM/SIGINT (for example, a stop from the IDE). Without the hook the
     * `finally` block in Main is skipped and TorrServer outlives the application.
     */
    fun startWithShutdownHook() {
        Runtime.getRuntime().addShutdownHook(
            Thread({ shutdown() }, "kmovie-torrserver-shutdown"),
        )
        startInBackground()
    }

    /** Idempotent: called from Main and from the shutdown hook. */
    fun shutdown() {
        if (!stopped.compareAndSet(false, true)) return
        if (!config.manageContainer) return
        runCatching {
            runBlocking {
                // The name is checked again right before the stop: between our start
                // and our exit something else (or the user) may have replaced the
                // container, and only a container this app created is ours to stop.
                val snapshot = docker.inspect(TorrServerContainer.NAME)
                if (snapshot?.let(TorrServerContainer::owns) == true) {
                    logger.info { "torrserver: stopping container" }
                    docker.stop(TorrServerContainer.NAME)
                }
            }
        }.onFailure { logger.warn(it) { "torrserver: cannot stop container on exit" } }
    }

    suspend fun ensureRunning(): TorrServerState = withContext(ioDispatcher) {
        val cfg = config
        if (!cfg.manageContainer) return@withContext attachExternal()

        if (!docker.available()) {
            val problem = docker.unavailableReason()
            return@withContext failed(problem?.messageKey ?: "dockerUnavailable", problem?.detail)
        }
        val snapshot = docker.inspect(TorrServerContainer.NAME)
        if (snapshot != null && !TorrServerContainer.owns(snapshot)) {
            logger.warn { "torrserver: container name is taken by a foreign container" }
            return@withContext failed("torrServerNameTaken")
        }
        // The port already serves another TorrServer (started by hand or by another
        // client): do not touch it and do not create ours, just connect to it.
        if (snapshot == null && client.isAvailable()) {
            val version = runCatchingCancellable { client.version() }.getOrDefault("")
            logger.info { "torrserver: attached to an existing server at $baseUrl ($version)" }
            val attached = TorrServerState.Running(version, managed = false)
            stateFlow.value = attached
            return@withContext attached
        }
        if (snapshot == null || containerDrifted(snapshot, cfg)) {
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
            docker.run(containerSpec(cfg))
        } else if (!snapshot.running) {
            logger.info { "torrserver: starting existing container" }
            preparing("torrServerStarting")
            docker.start(TorrServerContainer.NAME)
        } else {
            // The container survived a previous run: adopt it instead of recreating.
            logger.debug { "torrserver: adopting the running container" }
            preparing("torrServerConnecting")
        }
        waitUntilReady()
    }

    /** Connects to an already running TorrServer when the container is not managed. */
    suspend fun attachExternal(): TorrServerState = withContext(ioDispatcher) {
        preparing("torrServerConnecting")
        val version = runCatchingCancellable { client.version() }.getOrNull()
        if (version.isNullOrBlank()) {
            logger.warn { "torrserver: not reachable at $baseUrl" }
            return@withContext failed("torrServerNotRunning", docker.unavailableReason()?.detail)
        }
        TorrServerState.Running(version, managed = false).also { stateFlow.value = it }
    }

    /** Recreates the container after the image, port or folders changed. */
    suspend fun restartContainer(): TorrServerState = withContext(ioDispatcher) {
        if (!config.manageContainer) return@withContext attachExternal()
        logger.info { "torrserver: restarting container" }
        val snapshot = docker.inspect(TorrServerContainer.NAME)
        if (snapshot != null && TorrServerContainer.owns(snapshot)) {
            docker.remove(TorrServerContainer.NAME)
        }
        stateFlow.value = TorrServerState.Idle
        ensureRunning()
    }

    /** Applies live settings (cache, lifetime, seeding) to the running server. */
    suspend fun applyLiveSettings(): Result<Unit> = withContext(ioDispatcher) {
        runCatchingCancellable {
            if (!client.isAvailable()) throw TorrServerUnavailableException(baseUrl)
            val desired = desiredServerSettings(config)
            if (client.settings().differsFrom(desired)) client.applySettings(desired)
        }
    }

    /**
     * Disk usage and limits. Cache size comes from server reports
     * (`preloaded_bytes` / `loaded_size`) instead of walking the directory: the
     * cache holds tens of thousands of small files and `Files.walk` over them
     * hammers the disk. Free space is a cheap file-system call.
     */
    suspend fun storageInfo(torrents: List<TorrentStatus>): StorageInfo = withContext(ioDispatcher) {
        val cachePath = Path.of(configuration.paths.resolve(config.cachePath))
        // The cache directory may not exist yet, so ask the file system about the
        // nearest existing ancestor instead.
        val store: FileStore? = runCatching { Files.getFileStore(nearestExisting(cachePath)) }
            .onFailure { logger.debug(it) { "torrserver: cannot read file store for $cachePath" } }
            .getOrNull()
        val serverBytes = torrents.sumOf { it.cachedBytes }
        StorageInfo(
            cacheBytes = if (serverBytes > 0) serverBytes else directorySize(cachePath),
            cacheFiles = torrents.sumOf { it.allFiles.size.toLong() },
            freeBytes = runCatching { store?.usableSpace ?: 0L }
                .onFailure { logger.debug(it) { "torrserver: cannot read free space for $cachePath" } }
                .getOrDefault(0L),
        )
    }

    companion object {
        /** Config in container. */
        const val CONFIG_IN_CONTAINER = "/opt/ts/config"

        /** Cache in container. */
        const val CACHE_IN_CONTAINER = "/opt/ts/torrents"
    }
}

private fun logStartupFailure(error: Throwable) {
    if (
        error is DockerUnavailableException ||
        error is DockerCommandException ||
        error is TorrServerUnavailableException
    ) {
        logger.warn(error) { "torrserver: startup failed" }
    } else {
        logger.error(error) { "torrserver: startup failed" }
    }
}
