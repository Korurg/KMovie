package com.github.korurg.feature.torrserver

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.TorrServerConfig
import com.github.korurg.feature.docker.DockerService
import com.github.korurg.feature.torrserver.client.TorrServerClient
import com.github.korurg.feature.torrserver.domain.StorageInfo
import com.github.korurg.feature.torrserver.domain.TorrServerContainer
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.feature.torrserver.domain.TorrentSnapshot
import com.github.korurg.feature.torrserver.domain.desiredServerSettings
import com.github.korurg.feature.torrserver.exception.TorrServerUnavailableException
import com.github.korurg.feature.torrserver.mapper.toSnapshot
import com.github.korurg.feature.torrserver.settings.toApiSettings
import com.github.korurg.feature.torrserver.settings.toSettingsData
import com.github.korurg.feature.torrserver.storage.directorySize
import com.github.korurg.feature.torrserver.storage.nearestExisting
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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
    internal val docker: DockerService,
    internal val client: TorrServerClient,
    internal val configuration: ConfigurationService,
    internal val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val stateFlow = MutableStateFlow<TorrServerState>(TorrServerState.Idle)

    /** Current state. */
    val state: StateFlow<TorrServerState> = stateFlow.asStateFlow()

    /** Guards against a double stop: both Main and the shutdown hook may fire. */
    private val stopped = AtomicBoolean(false)

    /** Config. */
    val config: TorrServerConfig get() = configuration.appConfig.torrServerConfig

    /** Base URL. */
    val baseUrl: String get() = "http://127.0.0.1:${config.port}"

    private val container: TorrServerContainerService by lazy {
        TorrServerContainerService(
            docker = docker,
            client = client,
            configuration = configuration,
            stateFlow = stateFlow,
            applyLive = { applyLiveSettings() },
            specs = TorrServerContainerSpecService(configuration, ioDispatcher),
        )
    }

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

    /** Idempotent stop of the managed container; called from the composition root. */
    suspend fun shutdown() {
        if (!stopped.compareAndSet(false, true)) return
        if (!config.manageContainer) return
        withContext(ioDispatcher) {
            runCatchingCancellable {
                // The name is checked again right before the stop: between our start
                // and our exit something else (or the user) may have replaced the
                // container, and only a container this app created is ours to stop.
                val snapshot = docker.inspect(TorrServerContainer.NAME)
                if (snapshot?.let(TorrServerContainer::owns) == true) {
                    logger.info { "torrserver: stopping container" }
                    docker.stop(TorrServerContainer.NAME)
                }
            }.onFailure { logger.warn(it) { "torrserver: cannot stop container on exit" } }
        }
    }

    /** Ensures the server is reachable, creating or starting its container when managed. */
    suspend fun ensureRunning(): TorrServerState = container.ensureRunning()

    /** Connects to an already running TorrServer when the container is not managed. */
    suspend fun attachExternal(): TorrServerState = container.attachExternal()

    /** Recreates the container after the image, port or folders changed. */
    suspend fun restartContainer(): TorrServerState = container.restartContainer()

    /** Applies live settings (cache, lifetime, seeding) to the running server. */
    suspend fun applyLiveSettings(): Result<Unit> = withContext(ioDispatcher) {
        runCatchingCancellable {
            if (!client.isAvailable()) throw TorrServerUnavailableException(baseUrl)
            val desired = desiredServerSettings(config.toSettingsData()).toApiSettings()
            if (client.settings().differsFrom(desired)) client.applySettings(desired)
        }
    }

    /** All torrents known to the server. */
    suspend fun list(): List<TorrentSnapshot> = client.list().map { it.toSnapshot() }

    /** Deletes the torrent from the server library and its disk cache. */
    suspend fun remove(hash: String) = client.remove(hash)

    /** Unloads the torrent from memory, keeping it in the library and on disk. */
    suspend fun drop(hash: String) = client.drop(hash)

    /**
     * Disk usage and limits. Cache size comes from server reports
     * (`preloaded_bytes` / `loaded_size`) instead of walking the directory: the
     * cache holds tens of thousands of small files and `Files.walk` over them
     * hammers the disk. Free space is a cheap file-system call.
     */
    suspend fun storageInfo(torrents: List<TorrentSnapshot>): StorageInfo = withContext(ioDispatcher) {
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

    private fun failed(key: String, detail: String? = null): TorrServerState =
        TorrServerState.Failed(key, detail).also { stateFlow.value = it }
}

private fun logStartupFailure(error: Throwable) {
    if (
        error is TorrServerUnavailableException ||
        error.hasTypeNamed("DockerUnavailableException") ||
        error.hasTypeNamed("DockerCommandException")
    ) {
        logger.warn(error) { "torrserver: startup failed" }
    } else {
        logger.error(error) { "torrserver: startup failed" }
    }
}

private fun Throwable.hasTypeNamed(name: String): Boolean =
    generateSequence(this) { it.cause }.any { it.javaClass.simpleName == name }
