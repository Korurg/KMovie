package com.github.korurg.feature.jackett

import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.FlareSolverrConfig
import com.github.korurg.configuration.model.FlareSolverrMode
import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.docker.domain.ContainerSnapshot
import com.github.korurg.feature.docker.ensureNetwork
import com.github.korurg.feature.docker.exception.DockerUnavailableException
import com.github.korurg.feature.docker.remove
import com.github.korurg.feature.docker.run
import com.github.korurg.feature.docker.start
import com.github.korurg.feature.docker.stop
import com.github.korurg.feature.jackett.domain.JackettConnectionState
import com.github.korurg.feature.jackett.domain.JackettContainers
import com.github.korurg.feature.jackett.domain.JackettProxyConfig
import com.github.korurg.feature.jackett.domain.PreparedJackett
import com.github.korurg.shared.coroutines.runCatchingCancellable

internal suspend fun JackettDockerService.ensureRunning(connection: DockerJackettConnection): PreparedJackett {
    logger.debug { "jackett ${connection.id}: preparing Docker connection" }
    prepareDocker(connection)
    val selectedProxy = selectedProxy(connection)
    val hostNetwork = usesHostNetwork(selectedProxy)
    val desiredProxy = selectedProxy?.let { proxy ->
        JackettProxyRules.toConfig(
            proxy = proxy,
            hostNetwork = hostNetwork,
            preferHttp = proxy.isSocks && ProxyHttpProbe.supportsHttp(proxy.host, proxy.port),
        )
    }
    val fs = connection.flareSolverr
    val remoteFlareSolverrUrl = remoteFlareSolverrUrl(fs)
    if (fs.enabled && fs.mode == FlareSolverrMode.DOCKER) {
        prepareFlareSolverrDocker(connection, hostNetwork)
    }
    prepareDirectories(connection)
    runCatchingCancellable { seedPublicIndexersIfNeeded(connection) }.onFailure { error ->
        // A custom Jackett image may have no definitions or shell; do not block startup.
        logger.warn(error) { "jackett ${connection.id}: cannot seed public indexers" }
    }
    val configPath = serverConfigPath(connection)
    val managed = JackettManagedConfig(
        desiredUrl = desiredFlareSolverrUrl(fs, connection, hostNetwork, remoteFlareSolverrUrl),
        desiredProxy = desiredProxy,
        hostNetwork = hostNetwork,
    )
    val apiKey = initialApiKey(connection, configPath, managed)
    ensureJackettContainer(connection, desiredProxy, hostNetwork)
    waitUntilReady(connection)
    val resolvedApiKey = apiKey ?: finishApiKey(connection, configPath, managed)
    if (!fs.enabled || fs.mode != FlareSolverrMode.DOCKER) {
        stopContainer(
            connection.id,
            JackettContainers.flareSolverrName(connection.id),
            JackettContainers::ownsFlareSolverr,
        )
    }
    publish(connection.id, JackettConnectionState.Running())
    return PreparedJackett("http://127.0.0.1:${connection.port}", resolvedApiKey)
}

private fun JackettDockerService.usesHostNetwork(proxy: ProxyServer?): Boolean = proxy != null &&
    JackettProxyRules.isLoopback(proxy.host) &&
    JackettProxyRules.supportsHostNetwork()

private fun JackettDockerService.desiredFlareSolverrUrl(
    fs: FlareSolverrConfig,
    connection: DockerJackettConnection,
    hostNetwork: Boolean,
    remoteFlareSolverrUrl: String?,
): String = when {
    !fs.enabled -> ""
    fs.mode == FlareSolverrMode.DOCKER -> flareSolverrUrlFor(connection, hostNetwork)
    else -> remoteFlareSolverrUrl.orEmpty()
}

internal suspend fun JackettDockerService.recreateJackett(
    connection: DockerJackettConnection,
    proxy: JackettProxyConfig?,
    hostNetwork: Boolean,
) {
    logger.info { "jackett ${connection.id}: recreating Jackett container" }
    publish(connection.id, JackettConnectionState.Preparing("jackettStarting", null))
    docker.run(jackettSpec(connection, proxy, hostNetwork))
}

/** The proxy chosen for this connection, or the first usable one when no id was picked. */
private fun JackettDockerService.selectedProxy(connection: DockerJackettConnection): ProxyServer? {
    if (!connection.useProxy) return null
    val usable = configuration.appConfig.proxyConfig.usableServers
    val selectedId = connection.proxyServerId
    if (selectedId != null) {
        return usable.firstOrNull { it.id == selectedId }
            ?: throw DockerUnavailableException("selected proxy is disabled or missing")
    }
    return usable.firstOrNull()
        ?: throw DockerUnavailableException("no enabled proxy is configured for Jackett")
}

internal suspend fun JackettDockerService.stopContainer(
    id: String,
    name: String,
    owns: (ContainerSnapshot, String) -> Boolean,
) {
    val snapshot = docker.inspect(name) ?: return
    if (!owns(snapshot, id)) return
    logger.info { "jackett $id: stopping container $name" }
    if (snapshot.running) docker.stop(name)
    docker.remove(name)
}

private suspend fun JackettDockerService.prepareDocker(connection: DockerJackettConnection) {
    if (!docker.available()) {
        val problem = docker.unavailableReason()
        throw DockerUnavailableException(problem?.detail ?: problem?.messageKey ?: "docker unavailable")
    }
    val snapshot = docker.inspect(JackettContainers.jackettName(connection.id))
    if (snapshot != null && !JackettContainers.ownsJackett(snapshot, connection.id)) {
        throw DockerUnavailableException("container name ${JackettContainers.jackettName(connection.id)} is taken")
    }
}

private suspend fun JackettDockerService.prepareFlareSolverrDocker(
    connection: DockerJackettConnection,
    hostNetwork: Boolean,
) {
    val fs = connection.flareSolverr
    val name = JackettContainers.flareSolverrName(connection.id)
    val snapshot = docker.inspect(name)
    if (snapshot != null && !JackettContainers.ownsFlareSolverr(snapshot, connection.id)) {
        throw DockerUnavailableException("container name $name is taken")
    }
    val network = JackettContainers.networkName(connection.id)
    if (!hostNetwork) docker.ensureNetwork(network)
    if (snapshot == null || flareSolverrDrifted(snapshot, connection, hostNetwork)) {
        if (snapshot != null) {
            logger.info { "jackett ${connection.id}: recreating FlareSolverr container" }
            publish(connection.id, JackettConnectionState.Preparing("jackettRecreating", null))
            docker.remove(name)
        } else {
            logger.info { "jackett ${connection.id}: creating FlareSolverr container" }
        }
        ensureImage(fs.image, connection.id)
        publish(connection.id, JackettConnectionState.Preparing("jackettStarting", null))
        docker.run(flareSolverrSpec(connection, hostNetwork))
    } else if (!snapshot.running) {
        logger.info { "jackett ${connection.id}: starting FlareSolverr container" }
        publish(connection.id, JackettConnectionState.Preparing("jackettStarting", null))
        docker.start(name)
    } else {
        logger.debug { "jackett ${connection.id}: reusing the running FlareSolverr container" }
    }
    val url = "http://127.0.0.1:${fs.port}"
    logger.debug { "jackett ${connection.id}: waiting for FlareSolverr at $url" }
    val ready = waitFor(FLARE_SOLVERR_READY_TIMEOUT_MS) { clients.flareSolverrClient.healthy(url) }
    if (!ready) throw DockerUnavailableException("FlareSolverr did not become ready at $url")
}

private suspend fun JackettDockerService.ensureJackettContainer(
    connection: DockerJackettConnection,
    proxy: JackettProxyConfig?,
    hostNetwork: Boolean,
) {
    val name = JackettContainers.jackettName(connection.id)
    val network = JackettContainers.networkName(connection.id)
    docker.ensureNetwork(network)
    val snapshot = docker.inspect(name)
    if (snapshot == null || jackettDrifted(snapshot, connection, hostNetwork)) {
        if (snapshot != null) {
            logger.info { "jackett ${connection.id}: recreating Jackett container" }
            publish(connection.id, JackettConnectionState.Preparing("jackettRecreating", null))
            docker.remove(name)
        } else {
            logger.info { "jackett ${connection.id}: creating Jackett container" }
        }
        ensureImage(connection.image, connection.id)
        publish(connection.id, JackettConnectionState.Preparing("jackettStarting", null))
        docker.run(jackettSpec(connection, proxy, hostNetwork))
    } else if (!snapshot.running) {
        logger.info { "jackett ${connection.id}: starting Jackett container" }
        publish(connection.id, JackettConnectionState.Preparing("jackettStarting", null))
        docker.start(name)
    } else {
        logger.debug { "jackett ${connection.id}: reusing the running Jackett container" }
        publish(connection.id, JackettConnectionState.Preparing("jackettConnecting", null))
    }
}

private const val FLARE_SOLVERR_READY_TIMEOUT_MS = 30_000L
