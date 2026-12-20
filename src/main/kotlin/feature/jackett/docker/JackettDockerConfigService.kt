package com.github.korurg.feature.jackett.docker

import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.feature.jackett.client.JackettPublicIndexers
import com.github.korurg.feature.jackett.domain.JackettConnectionState
import com.github.korurg.feature.jackett.domain.JackettContainers
import com.github.korurg.feature.jackett.domain.JackettManagedConfig
import com.github.korurg.feature.jackett.exception.JackettDockerException
import io.github.oshai.kotlinlogging.KotlinLogging
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

private val logger = KotlinLogging.logger {}

private const val PULL_LINE_MAX_LENGTH = 120

/** Docker files, images and server-config management for one Jackett connection. */
internal class JackettDockerConfigService(
    private val dependencies: JackettDockerDependenciesService,
    private val spec: JackettDockerSpecService,
) {
    fun prepareDirectories(connection: DockerJackettConnection) {
        val dir = File(spec.configDirectory(connection))
        if (!dir.exists() && !dir.mkdirs()) {
            throw JackettDockerException("cannot create directory ${dir.path}")
        }
    }

    suspend fun seedPublicIndexersIfNeeded(connection: DockerJackettConnection) {
        val indexersDir = Path.of(spec.configDirectory(connection), JackettPublicIndexers.INDEXERS_RELATIVE_PATH)
        val marker = indexersDir.resolve(JackettPublicIndexers.MARKER_FILE)
        if (Files.exists(marker)) return
        ensureImage(connection.image, connection.id)
        dependencies.states.publish(
            connection.id,
            JackettConnectionState.Preparing("jackettSeedingIndexers", null),
        )
        val result = dependencies.network.runOnce(
            connection.image,
            listOf("sh", "-c", JackettPublicIndexers.LIST_SCRIPT),
        )
        if (result.exitCode != 0) {
            throw JackettDockerException(
                "cannot list public Jackett indexers: ${result.output.lineSequence().firstOrNull { it.isNotBlank() }}",
            )
        }
        val ids = JackettPublicIndexers.parseIds(result.output)
        if (ids.isEmpty()) throw JackettDockerException("no public Jackett indexers found")
        val created = JackettPublicIndexers.seed(indexersDir, ids)
        Files.writeString(marker, ids.size.toString())
        if (created > 0) {
            logger.info { "jackett ${connection.id}: seeded $created public indexers" }
            // A running container read indexers on start; drop it so the next step recreates it.
            val snapshot = dependencies.docker.inspect(JackettContainers.jackettName(connection.id))
            if (snapshot != null && snapshot.running && JackettContainers.ownsJackett(snapshot, connection.id)) {
                dependencies.docker.remove(JackettContainers.jackettName(connection.id))
            }
        }
    }

    suspend fun ensureImage(image: String, connectionId: String) {
        if (dependencies.docker.imagePresent(image)) return
        logger.info { "jackett $connectionId: pulling image $image" }
        dependencies.states.publish(connectionId, JackettConnectionState.Preparing("jackettPulling", image))
        dependencies.docker.pull(image).collect { line ->
            dependencies.states.publish(
                connectionId,
                JackettConnectionState.Preparing("jackettPulling", line.take(PULL_LINE_MAX_LENGTH)),
            )
        }
        if (!dependencies.docker.imagePresent(image)) {
            throw JackettDockerException("docker pull $image failed: image is still missing")
        }
    }

    suspend fun applyManagedConfigIfChanged(
        connection: DockerJackettConnection,
        configPath: Path,
        managed: JackettManagedConfig,
    ): Boolean {
        val fsChanged = dependencies.clients.serverConfigFile.flareSolverrUrl(configPath).orEmpty() !=
            managed.desiredUrl
        val proxyChanged = dependencies.clients.serverConfigFile.proxy(configPath) != managed.desiredProxy
        if (!fsChanged && !proxyChanged) return false
        logger.debug { "jackett ${connection.id}: managed config changed, updating the container" }
        val snapshot = dependencies.docker.inspect(JackettContainers.jackettName(connection.id))
        if (snapshot != null && snapshot.running) {
            dependencies.states.publish(
                connection.id,
                JackettConnectionState.Preparing("jackettRecreating", null),
            )
            dependencies.docker.remove(JackettContainers.jackettName(connection.id))
        }
        patchManagedConfig(configPath, managed)
        return true
    }

    private fun patchManagedConfig(configPath: Path, managed: JackettManagedConfig) {
        if (dependencies.clients.serverConfigFile.flareSolverrUrl(configPath).orEmpty() != managed.desiredUrl) {
            dependencies.clients.serverConfigFile.patchFlareSolverr(configPath, managed.desiredUrl)
        }
        if (dependencies.clients.serverConfigFile.proxy(configPath) != managed.desiredProxy) {
            dependencies.clients.serverConfigFile.patchProxy(configPath, managed.desiredProxy)
        }
    }

    suspend fun initialApiKey(
        connection: DockerJackettConnection,
        configPath: Path,
        managed: JackettManagedConfig,
    ): String? {
        val current = dependencies.clients.serverConfigFile.apiKey(configPath)
        return if (current != null && applyManagedConfigIfChanged(connection, configPath, managed)) {
            dependencies.clients.serverConfigFile.apiKey(configPath)
        } else {
            current
        }
    }
}
