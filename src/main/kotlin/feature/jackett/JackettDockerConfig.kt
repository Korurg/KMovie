package com.github.korurg.feature.jackett

import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.FlareSolverrConfig
import com.github.korurg.configuration.model.FlareSolverrMode
import com.github.korurg.feature.docker.exception.DockerCommandException
import com.github.korurg.feature.docker.exception.DockerUnavailableException
import com.github.korurg.feature.docker.remove
import com.github.korurg.feature.jackett.domain.JackettConnectionState
import com.github.korurg.feature.jackett.domain.JackettContainers
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

internal suspend fun JackettDockerService.remoteFlareSolverrUrl(fs: FlareSolverrConfig): String? {
    if (!fs.enabled || fs.mode != FlareSolverrMode.REMOTE) return null
    val url = fs.url.trim().trimEnd('/')
    if (url.isBlank()) throw DockerUnavailableException("FlareSolverr URL is required for remote mode")
    if (!clients.flareSolverrClient.healthy(url)) {
        throw DockerUnavailableException("FlareSolverr is unreachable at $url")
    }
    return url
}

/** Patches the existing file before the container starts; a running container is removed first. */
internal suspend fun JackettDockerService.applyManagedConfigIfChanged(
    connection: DockerJackettConnection,
    configPath: Path,
    managed: JackettManagedConfig,
): Boolean {
    val fsChanged = clients.serverConfigFile.flareSolverrUrl(configPath).orEmpty() != managed.desiredUrl
    val proxyChanged = clients.serverConfigFile.proxy(configPath) != managed.desiredProxy
    if (!fsChanged && !proxyChanged) return false
    logger.debug { "jackett ${connection.id}: managed config changed, updating the container" }
    val snapshot = docker.inspect(JackettContainers.jackettName(connection.id))
    if (snapshot != null && snapshot.running) {
        publish(connection.id, JackettConnectionState.Preparing("jackettRecreating", null))
        docker.remove(JackettContainers.jackettName(connection.id))
    }
    patchManagedConfig(configPath, managed)
    return true
}

private fun JackettDockerService.patchManagedConfig(configPath: Path, managed: JackettManagedConfig) {
    if (clients.serverConfigFile.flareSolverrUrl(configPath).orEmpty() != managed.desiredUrl) {
        clients.serverConfigFile.patchFlareSolverr(configPath, managed.desiredUrl)
    }
    if (clients.serverConfigFile.proxy(configPath) != managed.desiredProxy) {
        clients.serverConfigFile.patchProxy(configPath, managed.desiredProxy)
    }
}

internal suspend fun JackettDockerService.initialApiKey(
    connection: DockerJackettConnection,
    configPath: Path,
    managed: JackettManagedConfig,
): String? {
    val current = clients.serverConfigFile.apiKey(configPath)
    return if (current != null && applyManagedConfigIfChanged(connection, configPath, managed)) {
        clients.serverConfigFile.apiKey(configPath)
    } else {
        current
    }
}

internal suspend fun JackettDockerService.finishApiKey(
    connection: DockerJackettConnection,
    configPath: Path,
    managed: JackettManagedConfig,
): String {
    var apiKey = waitForApiKey(configPath)
    if (applyManagedConfigIfChanged(connection, configPath, managed)) {
        publish(connection.id, JackettConnectionState.Preparing("jackettRecreating", null))
        docker.remove(JackettContainers.jackettName(connection.id))
        patchManagedConfig(configPath, managed)
        recreateJackett(connection, managed.desiredProxy, managed.hostNetwork)
        waitUntilReady(connection)
        apiKey = waitForApiKey(configPath)
    }
    return apiKey
}

internal fun JackettDockerService.prepareDirectories(connection: DockerJackettConnection) {
    val dir = File(configDirectory(connection))
    if (!dir.exists() && !dir.mkdirs()) {
        throw DockerUnavailableException("cannot create directory ${dir.path}")
    }
}

internal suspend fun JackettDockerService.seedPublicIndexersIfNeeded(connection: DockerJackettConnection) {
    val indexersDir = Path.of(configDirectory(connection), JackettPublicIndexers.INDEXERS_RELATIVE_PATH)
    val marker = indexersDir.resolve(JackettPublicIndexers.MARKER_FILE)
    if (Files.exists(marker)) return
    ensureImage(connection.image, connection.id)
    publish(connection.id, JackettConnectionState.Preparing("jackettSeedingIndexers", null))
    val result = docker.runOnce(connection.image, listOf("sh", "-c", JackettPublicIndexers.LIST_SCRIPT))
    if (result.exitCode != 0) {
        throw DockerUnavailableException(
            "cannot list public Jackett indexers: ${result.output.lineSequence().firstOrNull { it.isNotBlank() }}",
        )
    }
    val ids = JackettPublicIndexers.parseIds(result.output)
    if (ids.isEmpty()) throw DockerUnavailableException("no public Jackett indexers found")
    val created = JackettPublicIndexers.seed(indexersDir, ids)
    Files.writeString(marker, ids.size.toString())
    if (created > 0) {
        logger.info { "jackett ${connection.id}: seeded $created public indexers" }
        // A running container read indexers on start; drop it so the next step recreates it.
        val snapshot = docker.inspect(JackettContainers.jackettName(connection.id))
        if (snapshot != null && snapshot.running && JackettContainers.ownsJackett(snapshot, connection.id)) {
            docker.remove(JackettContainers.jackettName(connection.id))
        }
    }
}

internal suspend fun JackettDockerService.ensureImage(image: String, connectionId: String) {
    if (docker.imagePresent(image)) return
    logger.info { "jackett $connectionId: pulling image $image" }
    publish(connectionId, JackettConnectionState.Preparing("jackettPulling", image))
    docker.pull(image).collect { line ->
        publish(connectionId, JackettConnectionState.Preparing("jackettPulling", line.take(PULL_LINE_MAX_LENGTH)))
    }
    if (!docker.imagePresent(image)) {
        throw DockerCommandException(listOf("docker", "pull", image), -1, "image is still missing")
    }
}

internal fun JackettDockerService.configDirectory(connection: DockerJackettConnection): String =
    configuration.paths.resolve(connection.resolvedConfigPath)

internal fun JackettDockerService.serverConfigPath(connection: DockerJackettConnection): Path =
    Path.of(configDirectory(connection), JackettServerConfigFile.SERVER_CONFIG_RELATIVE_PATH)

internal fun JackettDockerService.flareSolverrUrlFor(
    connection: DockerJackettConnection,
    hostNetwork: Boolean,
): String {
    val fs = connection.flareSolverr
    return if (fs.mode == FlareSolverrMode.DOCKER) {
        if (hostNetwork) {
            "http://127.0.0.1:${fs.port}"
        } else {
            "http://${JackettContainers.flareSolverrName(connection.id)}:${FlareSolverrConfig.CONTAINER_PORT}"
        }
    } else {
        fs.url.trim().trimEnd('/')
    }
}

private const val PULL_LINE_MAX_LENGTH = 120
