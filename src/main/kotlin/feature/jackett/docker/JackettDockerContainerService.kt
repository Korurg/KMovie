package com.github.korurg.feature.jackett.docker

import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.FlareSolverrMode
import com.github.korurg.feature.docker.DockerNetworkService
import com.github.korurg.feature.docker.DockerService
import com.github.korurg.feature.docker.domain.ContainerSnapshot
import com.github.korurg.feature.jackett.client.ProxyHttpProbe
import com.github.korurg.feature.jackett.domain.JackettConnectionState
import com.github.korurg.feature.jackett.domain.JackettContainers
import com.github.korurg.feature.jackett.domain.JackettManagedConfig
import com.github.korurg.feature.jackett.domain.JackettProxyConfig
import com.github.korurg.feature.jackett.domain.JackettProxyRules
import com.github.korurg.feature.jackett.domain.JackettProxySource
import com.github.korurg.feature.jackett.domain.PreparedJackett
import com.github.korurg.feature.jackett.exception.JackettDockerException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import java.nio.file.Path

private val logger = KotlinLogging.logger {}

/** Prepares and starts Jackett and FlareSolverr containers for one connection. */
internal class JackettDockerContainerService(
    private val dependencies: JackettDockerDependenciesService,
    private val spec: JackettDockerSpecService,
    private val wait: JackettDockerWaitService,
    private val config: JackettDockerConfigService,
) {
    suspend fun ensureRunning(connection: DockerJackettConnection): PreparedJackett {
        logger.debug { "jackett ${connection.id}: preparing Docker connection" }
        prepareDocker(connection)
        val selectedProxy = spec.selectedProxy(connection)
        val hostNetwork = spec.usesHostNetwork(selectedProxy)
        val desiredProxy = selectedProxy?.let { proxy ->
            JackettProxyRules.toConfig(
                JackettProxySource(
                    host = proxy.host,
                    port = proxy.port,
                    isSocks = proxy.isSocks,
                    username = proxy.username,
                    password = proxy.password,
                ),
                hostNetwork = hostNetwork,
                preferHttp = proxy.isSocks && ProxyHttpProbe.supportsHttp(proxy.host, proxy.port),
            )
        }
        val fs = connection.flareSolverr
        val remoteFlareSolverrUrl = wait.remoteFlareSolverrUrl(fs)
        if (fs.enabled && fs.mode == FlareSolverrMode.DOCKER) {
            prepareFlareSolverrDocker(connection, hostNetwork)
        }
        config.prepareDirectories(connection)
        runCatchingCancellable { config.seedPublicIndexersIfNeeded(connection) }.onFailure { error ->
            // A custom Jackett image may have no definitions or shell; do not block startup.
            logger.warn(error) { "jackett ${connection.id}: cannot seed public indexers" }
        }
        val configPath = spec.serverConfigPath(connection)
        val managed = JackettManagedConfig(
            desiredUrl = spec.desiredFlareSolverrUrl(fs, connection, hostNetwork, remoteFlareSolverrUrl),
            desiredProxy = desiredProxy,
            hostNetwork = hostNetwork,
        )
        val apiKey = config.initialApiKey(connection, configPath, managed)
        ensureJackettContainer(connection, desiredProxy, hostNetwork)
        wait.waitUntilReady(connection)
        val resolvedApiKey = apiKey ?: finishApiKey(connection, configPath, managed)
        if (!fs.enabled || fs.mode != FlareSolverrMode.DOCKER) {
            stopContainer(
                connection.id,
                JackettContainers.flareSolverrName(connection.id),
                JackettContainers::ownsFlareSolverr,
            )
        }
        dependencies.states.publish(connection.id, JackettConnectionState.Running())
        return PreparedJackett("http://127.0.0.1:${connection.port}", resolvedApiKey)
    }

    suspend fun inspectOwned(name: String): ContainerSnapshot? = runCatchingCancellable {
        dependencies.docker.inspect(name)
    }.getOrNull()

    suspend fun stopContainer(id: String, name: String, owns: (ContainerSnapshot, String) -> Boolean) {
        val snapshot = dockerCall { inspect(name) } ?: return
        if (!owns(snapshot, id)) return
        logger.info { "jackett $id: stopping container $name" }
        if (snapshot.running) dockerCall { stop(name) }
        dockerCall { remove(name) }
    }

    private suspend fun prepareDocker(connection: DockerJackettConnection) {
        if (!dockerCall { available() }) {
            val problem = dockerCall { unavailableReason() }
            throw JackettDockerException(problem?.detail ?: problem?.messageKey ?: "docker unavailable")
        }
        val snapshot = dockerCall { inspect(JackettContainers.jackettName(connection.id)) }
        if (snapshot != null && !JackettContainers.ownsJackett(snapshot, connection.id)) {
            throw JackettDockerException("container name ${JackettContainers.jackettName(connection.id)} is taken")
        }
    }

    private suspend fun prepareFlareSolverrDocker(connection: DockerJackettConnection, hostNetwork: Boolean) {
        val fs = connection.flareSolverr
        val name = JackettContainers.flareSolverrName(connection.id)
        val snapshot = dockerCall { inspect(name) }
        if (snapshot != null && !JackettContainers.ownsFlareSolverr(snapshot, connection.id)) {
            throw JackettDockerException("container name $name is taken")
        }
        val network = JackettContainers.networkName(connection.id)
        if (!hostNetwork) networkCall { ensureNetwork(network) }
        if (snapshot == null || spec.flareSolverrDrifted(snapshot, connection, hostNetwork)) {
            if (snapshot != null) {
                logger.info { "jackett ${connection.id}: recreating FlareSolverr container" }
                dependencies.states.publish(
                    connection.id,
                    JackettConnectionState.Preparing("jackettRecreating", null),
                )
                dockerCall { remove(name) }
            } else {
                logger.info { "jackett ${connection.id}: creating FlareSolverr container" }
            }
            config.ensureImage(fs.image, connection.id)
            dependencies.states.publish(
                connection.id,
                JackettConnectionState.Preparing("jackettStarting", null),
            )
            dockerCall { run(spec.flareSolverrSpec(connection, hostNetwork)) }
        } else if (!snapshot.running) {
            logger.info { "jackett ${connection.id}: starting FlareSolverr container" }
            dependencies.states.publish(
                connection.id,
                JackettConnectionState.Preparing("jackettStarting", null),
            )
            dockerCall { start(name) }
        } else {
            logger.debug { "jackett ${connection.id}: reusing the running FlareSolverr container" }
        }
        wait.awaitFlareSolverr(fs.port)
    }

    private suspend fun ensureJackettContainer(
        connection: DockerJackettConnection,
        proxy: JackettProxyConfig?,
        hostNetwork: Boolean,
    ) {
        val name = JackettContainers.jackettName(connection.id)
        val network = JackettContainers.networkName(connection.id)
        networkCall { ensureNetwork(network) }
        val snapshot = dockerCall { inspect(name) }
        if (snapshot == null || spec.jackettDrifted(snapshot, connection, hostNetwork)) {
            if (snapshot != null) {
                logger.info { "jackett ${connection.id}: recreating Jackett container" }
                dependencies.states.publish(
                    connection.id,
                    JackettConnectionState.Preparing("jackettRecreating", null),
                )
                dockerCall { remove(name) }
            } else {
                logger.info { "jackett ${connection.id}: creating Jackett container" }
            }
            config.ensureImage(connection.image, connection.id)
            dependencies.states.publish(
                connection.id,
                JackettConnectionState.Preparing("jackettStarting", null),
            )
            dockerCall { run(spec.jackettSpec(connection, proxy, hostNetwork)) }
        } else if (!snapshot.running) {
            logger.info { "jackett ${connection.id}: starting Jackett container" }
            dependencies.states.publish(
                connection.id,
                JackettConnectionState.Preparing("jackettStarting", null),
            )
            dockerCall { start(name) }
        } else {
            logger.debug { "jackett ${connection.id}: reusing the running Jackett container" }
            dependencies.states.publish(
                connection.id,
                JackettConnectionState.Preparing("jackettConnecting", null),
            )
        }
    }

    private suspend fun recreateJackett(
        connection: DockerJackettConnection,
        proxy: JackettProxyConfig?,
        hostNetwork: Boolean,
    ) {
        logger.info { "jackett ${connection.id}: recreating Jackett container" }
        dependencies.states.publish(connection.id, JackettConnectionState.Preparing("jackettStarting", null))
        dockerCall { run(spec.jackettSpec(connection, proxy, hostNetwork)) }
    }

    private suspend fun finishApiKey(
        connection: DockerJackettConnection,
        configPath: Path,
        managed: JackettManagedConfig,
    ): String {
        var apiKey = wait.waitForApiKey(configPath)
        if (config.applyManagedConfigIfChanged(connection, configPath, managed)) {
            dependencies.states.publish(
                connection.id,
                JackettConnectionState.Preparing("jackettRecreating", null),
            )
            dockerCall { remove(JackettContainers.jackettName(connection.id)) }
            recreateJackett(connection, managed.desiredProxy, managed.hostNetwork)
            wait.waitUntilReady(connection)
            apiKey = wait.waitForApiKey(configPath)
        }
        return apiKey
    }

    private suspend fun <T> dockerCall(block: suspend DockerService.() -> T): T =
        runCatchingCancellable { dependencies.docker.block() }.getOrElse { error ->
            if (error is JackettDockerException) throw error
            throw JackettDockerException(error.message ?: "docker operation failed", error)
        }

    private suspend fun <T> networkCall(block: suspend DockerNetworkService.() -> T): T =
        runCatchingCancellable { dependencies.network.block() }.getOrElse { error ->
            if (error is JackettDockerException) throw error
            throw JackettDockerException(error.message ?: "docker operation failed", error)
        }
}
