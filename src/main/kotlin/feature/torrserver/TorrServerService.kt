package com.github.korurg.feature.torrserver

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.TorrServerConfig
import com.github.korurg.feature.docker.DockerCli
import com.github.korurg.feature.docker.domain.ContainerSnapshot
import com.github.korurg.feature.docker.domain.ContainerSpec
import com.github.korurg.feature.docker.domain.MountPoint
import com.github.korurg.feature.docker.domain.PortBinding
import com.github.korurg.feature.docker.exception.DockerCommandException
import com.github.korurg.feature.docker.exception.DockerUnavailableException
import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.feature.torrserver.client.TorrServerClient
import com.github.korurg.feature.torrserver.domain.StorageInfo
import com.github.korurg.feature.torrserver.domain.TorrServerContainer
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.feature.torrserver.domain.desiredServerSettings
import com.github.korurg.feature.torrserver.exception.TorrServerUnavailableException
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File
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
    private val docker: DockerCli,
    private val client: TorrServerClient,
    private val configuration: ConfigurationService,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<TorrServerState>(TorrServerState.Idle)
    val state: StateFlow<TorrServerState> = _state.asStateFlow()

    /** Guards against a double stop: both Main and the shutdown hook may fire. */
    private val stopped = AtomicBoolean(false)

    val config: TorrServerConfig get() = configuration.appConfig.torrServerConfig

    val baseUrl: String get() = "http://127.0.0.1:${config.port}"

    /** Starts the server on application startup; called from Main. */
    fun startInBackground() {
        scope.launch(Dispatchers.IO) {
            runCatching { ensureRunning() }
                .onFailure {
                    logger.error(it) { "torrserver: startup failed" }
                    // A failed start must be visible: leaving the previous Preparing
                    // state on screen says "still starting" forever.
                    if (_state.value !is TorrServerState.Failed) {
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
                if (snapshot?.let(TorrServerContainer::owns) == true) docker.stop(TorrServerContainer.NAME)
            }
        }.onFailure { logger.warn(it) { "torrserver: cannot stop container on exit" } }
    }

    suspend fun ensureRunning(): TorrServerState = withContext(Dispatchers.IO) {
        val cfg = config
        if (!cfg.manageContainer) return@withContext attachExternal()

        if (!docker.available()) {
            val problem = docker.unavailableReason()
            return@withContext failed(problem?.messageKey ?: "dockerUnavailable", problem?.detail)
        }
        val snapshot = docker.inspect(TorrServerContainer.NAME)
        if (snapshot != null && !TorrServerContainer.owns(snapshot)) {
            return@withContext failed("torrServerNameTaken")
        }
        // The port already serves another TorrServer (started by hand or by another
        // client): do not touch it and do not create ours, just connect to it.
        if (snapshot == null && client.isAvailable()) {
            val version = runCatching { client.version() }.getOrDefault("")
            logger.info { "torrserver: attached to an existing server at $baseUrl ($version)" }
            val attached = TorrServerState.Running(version, managed = false)
            _state.value = attached
            return@withContext attached
        }
        if (snapshot == null || containerDrifted(snapshot, cfg)) {
            if (snapshot != null) {
                preparing("torrServerRecreating")
                docker.remove(TorrServerContainer.NAME)
            }
            ensureImage(cfg.image)
            prepareDirectories(cfg)
            preparing("torrServerStarting")
            docker.run(containerSpec(cfg))
        } else if (!snapshot.running) {
            preparing("torrServerStarting")
            docker.start(TorrServerContainer.NAME)
        } else {
            // The container survived a previous run: adopt it instead of recreating.
            preparing("torrServerConnecting")
        }
        waitUntilReady()
    }

    /** Connects to an already running TorrServer when the container is not managed. */
    suspend fun attachExternal(): TorrServerState = withContext(Dispatchers.IO) {
        preparing("torrServerConnecting")
        val version = runCatching { client.version() }.getOrNull()
        if (version.isNullOrBlank()) {
            return@withContext failed("torrServerNotRunning", docker.unavailableReason()?.detail)
        }
        TorrServerState.Running(version, managed = false).also { _state.value = it }
    }

    /** Recreates the container after the image, port or folders changed. */
    suspend fun restartContainer(): TorrServerState = withContext(Dispatchers.IO) {
        if (!config.manageContainer) return@withContext attachExternal()
        docker.inspect(TorrServerContainer.NAME)
            ?.takeIf { TorrServerContainer.owns(it) }
            ?.let { docker.remove(TorrServerContainer.NAME) }
        _state.value = TorrServerState.Idle
        ensureRunning()
    }

    /** Applies live settings (cache, lifetime, seeding) to the running server. */
    suspend fun applyLiveSettings(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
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
    suspend fun storageInfo(torrents: List<TorrentStatus>): StorageInfo = withContext(Dispatchers.IO) {
        val cachePath = Path.of(configuration.paths.resolve(config.cachePath))
        // The cache directory may not exist yet, so ask the file system about the
        // nearest existing ancestor instead.
        val store: FileStore? = runCatching { Files.getFileStore(nearestExisting(cachePath)) }.getOrNull()
        val serverBytes = torrents.sumOf { it.cachedBytes }
        StorageInfo(
            cacheBytes = if (serverBytes > 0) serverBytes else directorySize(cachePath),
            cacheFiles = torrents.sumOf { it.allFiles.size.toLong() },
            freeBytes = runCatching { store?.usableSpace ?: 0L }.getOrDefault(0L),
        )
    }

    private fun nearestExisting(path: Path): Path =
        generateSequence(path) { it.parent }.firstOrNull { Files.exists(it) } ?: path

    /** Fallback for when the server reported nothing (all torrents are only in the DB). */
    private fun directorySize(root: Path): Long {
        if (!Files.isDirectory(root)) return 0
        var bytes = 0L
        runCatching {
            Files.walk(root).use { stream ->
                stream.filter { Files.isRegularFile(it) }.forEach { file ->
                    bytes += runCatching { Files.size(file) }.getOrDefault(0L)
                }
            }
        }
        return bytes
    }

    private fun containerSpec(cfg: TorrServerConfig) = ContainerSpec(
        name = TorrServerContainer.NAME,
        image = cfg.image,
        labels = mapOf(TorrServerContainer.MANAGED_LABEL to TorrServerContainer.MANAGED_LABEL_VALUE),
        // The TorrServer image reads its settings from these variables: the port and
        // both folders inside the container are its own convention, not Docker's.
        // No TS_DONTKILL here: the image turns SIGTERM into `/shutdown` only when it
        // is unset, and the container is stopped with SIGTERM on exit.
        environment = mapOf(
            "TS_PORT" to cfg.port.toString(),
            "TS_CONF_PATH" to CONFIG_IN_CONTAINER,
            "TS_TORR_DIR" to CACHE_IN_CONTAINER,
        ),
        ports = listOf(PortBinding(hostIp = "127.0.0.1", hostPort = cfg.port, containerPort = cfg.port)),
        mounts = listOf(
            MountPoint(configuration.paths.resolve(cfg.configPath), CONFIG_IN_CONTAINER),
            MountPoint(configuration.paths.resolve(cfg.cachePath), CACHE_IN_CONTAINER),
        ),
        // Otherwise the daemon restarts TorrServer after kmovie has exited.
        restartPolicy = "no",
        removeOnExit = true,
    )

    /** A meaningful difference from the running container: image, port or mounts. */
    private fun containerDrifted(snapshot: ContainerSnapshot, cfg: TorrServerConfig): Boolean =
        snapshot.image != cfg.image ||
            !snapshot.portBindings.contains(
                PortBinding(hostIp = "127.0.0.1", hostPort = cfg.port, containerPort = cfg.port),
            ) ||
            !snapshot.mountPoints.contains(
                MountPoint(
                    configuration.paths.resolve(cfg.configPath),
                    CONFIG_IN_CONTAINER,
                ),
            ) ||
            !snapshot.mountPoints.contains(
                MountPoint(
                    configuration.paths.resolve(cfg.cachePath),
                    CACHE_IN_CONTAINER,
                ),
            )

    private suspend fun ensureImage(image: String) {
        if (docker.imagePresent(image)) return
        preparing("torrServerPulling", image)
        docker.pull(image).collect { line -> preparing("torrServerPulling", line.take(120)) }
        if (!docker.imagePresent(image)) {
            throw DockerCommandException(listOf("docker", "pull", image), -1, "image is still missing")
        }
    }

    private fun prepareDirectories(cfg: TorrServerConfig) {
        listOf(cfg.cachePath, cfg.configPath).forEach { raw ->
            val dir = File(configuration.paths.resolve(raw))
            if (!dir.exists() && !dir.mkdirs()) {
                throw DockerUnavailableException("cannot create directory ${dir.path}")
            }
        }
    }

    /** Waits until `/echo` returns a version. */
    private suspend fun waitUntilReady(timeoutMillis: Long = 60_000): TorrServerState {
        val startedAt = System.currentTimeMillis()
        var reportedConnecting = false
        while (System.currentTimeMillis() - startedAt < timeoutMillis) {
            val version = runCatching { client.version() }.getOrNull()
            if (!version.isNullOrBlank()) {
                val state = TorrServerState.Running(version, managed = config.manageContainer)
                _state.value = state
                // The returned Result already carries the failure: wrapping the call in
                // another `runCatching` turned a failed apply into a successful outer
                // result and hid it from the user.
                applyLiveSettings()
                    .onFailure { logger.warn(it) { "torrserver: cannot apply settings after start" } }
                return state
            }
            if (!reportedConnecting) {
                preparing("torrServerConnecting")
                reportedConnecting = true
            }
            delay(1_000)
        }
        val logs = runCatching { docker.logs(TorrServerContainer.NAME) }.getOrDefault("")
        logger.warn { "torrserver did not become ready in time: $logs" }
        return failed("torrServerStartTimeout", logs.lineSequence().lastOrNull { it.isNotBlank() })
    }

    private fun preparing(key: String, detail: String? = null): TorrServerState =
        TorrServerState.Preparing(key, detail).also { _state.value = it }

    private fun failed(key: String, detail: String? = null): TorrServerState =
        TorrServerState.Failed(key, detail).also { _state.value = it }

    companion object {
        const val CONFIG_IN_CONTAINER = "/opt/ts/config"
        const val CACHE_IN_CONTAINER = "/opt/ts/torrents"
    }
}
