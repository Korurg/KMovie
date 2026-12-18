package com.github.korurg.feature.torrserver

import com.github.korurg.configuration.model.TorrServerConfig
import com.github.korurg.feature.docker.domain.ContainerSnapshot
import com.github.korurg.feature.docker.domain.ContainerSpec
import com.github.korurg.feature.docker.domain.MountPoint
import com.github.korurg.feature.docker.domain.PortBinding
import com.github.korurg.feature.docker.exception.DockerCommandException
import com.github.korurg.feature.docker.exception.DockerUnavailableException
import com.github.korurg.feature.docker.logs
import com.github.korurg.feature.torrserver.domain.TorrServerContainer
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.delay
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

private val logger = KotlinLogging.logger {}

private const val PULL_LINE_MAX_LENGTH = 120
private const val READY_POLL_DELAY_MILLIS = 1_000L

internal fun TorrServerService.nearestExisting(path: Path): Path =
    generateSequence(path) { it.parent }.firstOrNull { Files.exists(it) } ?: path

/** Fallback for when the server reported nothing (all torrents are only in the DB). */
internal fun TorrServerService.directorySize(root: Path): Long {
    if (!Files.isDirectory(root)) return 0
    var bytes = 0L
    runCatching {
        Files.walk(root).use { stream ->
            stream.filter { Files.isRegularFile(it) }.forEach { file ->
                bytes += runCatching { Files.size(file) }
                    .onFailure { logger.debug(it) { "torrserver: cannot read size of $file" } }
                    .getOrDefault(0L)
            }
        }
    }.onFailure { logger.debug(it) { "torrserver: cannot measure cache directory $root" } }
    return bytes
}

internal fun TorrServerService.containerSpec(cfg: TorrServerConfig) = ContainerSpec(
    name = TorrServerContainer.NAME,
    image = cfg.image,
    labels = mapOf(TorrServerContainer.MANAGED_LABEL to TorrServerContainer.MANAGED_LABEL_VALUE),
    // The TorrServer image reads its settings from these variables: the port and
    // both folders inside the container are its own convention, not Docker's.
    // No TS_DONTKILL here: the image turns SIGTERM into `/shutdown` only when it
    // is unset, and the container is stopped with SIGTERM on exit.
    environment = mapOf(
        "TS_PORT" to cfg.port.toString(),
        "TS_CONF_PATH" to TorrServerService.CONFIG_IN_CONTAINER,
        "TS_TORR_DIR" to TorrServerService.CACHE_IN_CONTAINER,
    ),
    ports = listOf(PortBinding(hostIp = "127.0.0.1", hostPort = cfg.port, containerPort = cfg.port)),
    mounts = listOf(
        MountPoint(configuration.paths.resolve(cfg.configPath), TorrServerService.CONFIG_IN_CONTAINER),
        MountPoint(configuration.paths.resolve(cfg.cachePath), TorrServerService.CACHE_IN_CONTAINER),
    ),
    // Otherwise the daemon restarts TorrServer after kmovie has exited.
    restartPolicy = "no",
    removeOnExit = true,
)

/** A meaningful difference from the running container: image, port or mounts. */
internal fun TorrServerService.containerDrifted(snapshot: ContainerSnapshot, cfg: TorrServerConfig): Boolean =
    snapshot.image != cfg.image ||
        !snapshot.portBindings.contains(
            PortBinding(hostIp = "127.0.0.1", hostPort = cfg.port, containerPort = cfg.port),
        ) ||
        !snapshot.mountPoints.contains(
            MountPoint(
                configuration.paths.resolve(cfg.configPath),
                TorrServerService.CONFIG_IN_CONTAINER,
            ),
        ) ||
        !snapshot.mountPoints.contains(
            MountPoint(
                configuration.paths.resolve(cfg.cachePath),
                TorrServerService.CACHE_IN_CONTAINER,
            ),
        )

internal suspend fun TorrServerService.ensureImage(image: String) {
    if (docker.imagePresent(image)) return
    logger.info { "torrserver: pulling image $image" }
    preparing("torrServerPulling", image)
    docker.pull(image).collect { line -> preparing("torrServerPulling", line.take(PULL_LINE_MAX_LENGTH)) }
    if (!docker.imagePresent(image)) {
        throw DockerCommandException(listOf("docker", "pull", image), -1, "image is still missing")
    }
}

internal fun TorrServerService.prepareDirectories(cfg: TorrServerConfig) {
    listOf(cfg.cachePath, cfg.configPath).forEach { raw ->
        val dir = File(configuration.paths.resolve(raw))
        if (!dir.exists() && !dir.mkdirs()) {
            throw DockerUnavailableException("cannot create directory ${dir.path}")
        }
    }
}

/** Waits until `/echo` returns a version. */
internal suspend fun TorrServerService.waitUntilReady(timeoutMillis: Long = 60_000): TorrServerState {
    val startedAt = System.currentTimeMillis()
    var reportedConnecting = false
    logger.debug { "torrserver: waiting for the server at $baseUrl" }
    while (System.currentTimeMillis() - startedAt < timeoutMillis) {
        val version = runCatchingCancellable { client.version() }.getOrNull()
        if (!version.isNullOrBlank()) {
            val state = TorrServerState.Running(version, managed = config.manageContainer)
            stateFlow.value = state
            logger.info { "torrserver: ready at $baseUrl (version $version, managed=${state.managed})" }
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
        delay(READY_POLL_DELAY_MILLIS)
    }
    val logs = runCatchingCancellable { docker.logs(TorrServerContainer.NAME) }.getOrDefault("")
    logger.warn { "torrserver did not become ready in time: $logs" }
    return failed("torrServerStartTimeout", logs.lineSequence().lastOrNull { it.isNotBlank() })
}

internal fun TorrServerService.preparing(key: String, detail: String? = null): TorrServerState =
    TorrServerState.Preparing(key, detail).also { stateFlow.value = it }

internal fun TorrServerService.failed(key: String, detail: String? = null): TorrServerState =
    TorrServerState.Failed(key, detail).also { stateFlow.value = it }
