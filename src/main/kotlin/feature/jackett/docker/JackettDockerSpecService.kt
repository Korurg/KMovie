package com.github.korurg.feature.jackett.docker

import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.FlareSolverrConfig
import com.github.korurg.configuration.model.FlareSolverrMode
import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.docker.domain.ContainerSnapshot
import com.github.korurg.feature.docker.domain.ContainerSpec
import com.github.korurg.feature.docker.domain.MountPoint
import com.github.korurg.feature.docker.domain.PortBinding
import com.github.korurg.feature.jackett.client.JackettServerConfigFile
import com.github.korurg.feature.jackett.domain.JackettContainers
import com.github.korurg.feature.jackett.domain.JackettProxyConfig
import com.github.korurg.feature.jackett.domain.JackettProxyRules
import com.github.korurg.feature.jackett.exception.JackettDockerException
import java.nio.file.Path

/** Container specs, drift checks and config paths for Jackett and FlareSolverr. */
internal class JackettDockerSpecService(private val dependencies: JackettDockerDependenciesService) {

    fun configDirectory(connection: DockerJackettConnection): String =
        dependencies.configuration.paths.resolve(connection.resolvedConfigPath)

    fun serverConfigPath(connection: DockerJackettConnection): Path =
        Path.of(configDirectory(connection), JackettServerConfigFile.SERVER_CONFIG_RELATIVE_PATH)

    fun usesHostNetwork(proxy: ProxyServer?): Boolean = proxy != null &&
        JackettProxyRules.isLoopback(proxy.host) &&
        JackettProxyRules.supportsHostNetwork()

    fun desiredFlareSolverrUrl(
        fs: FlareSolverrConfig,
        connection: DockerJackettConnection,
        hostNetwork: Boolean,
        remoteFlareSolverrUrl: String?,
    ): String = when {
        !fs.enabled -> ""
        fs.mode == FlareSolverrMode.DOCKER -> flareSolverrUrlFor(connection, hostNetwork)
        else -> remoteFlareSolverrUrl.orEmpty()
    }

    fun selectedProxy(connection: DockerJackettConnection): ProxyServer? {
        if (!connection.useProxy) return null
        val usable = dependencies.configuration.appConfig.proxyConfig.usableServers
        val selectedId = connection.proxyServerId
        if (selectedId != null) {
            return usable.firstOrNull { it.id == selectedId }
                ?: throw JackettDockerException("selected proxy is disabled or missing")
        }
        return usable.firstOrNull()
            ?: throw JackettDockerException("no enabled proxy is configured for Jackett")
    }

    fun flareSolverrUrlFor(connection: DockerJackettConnection, hostNetwork: Boolean): String {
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

    fun jackettSpec(
        connection: DockerJackettConnection,
        proxy: JackettProxyConfig?,
        hostNetwork: Boolean,
    ): ContainerSpec {
        val network = JackettContainers.networkName(connection.id)
        val extraHosts = if (!hostNetwork && proxy?.host == JackettProxyRules.HOST_GATEWAY) {
            listOf("${JackettProxyRules.HOST_GATEWAY}:host-gateway")
        } else {
            emptyList()
        }
        val environment = buildMap {
            put("PUID", connection.puid.toString())
            put("PGID", connection.pgid.toString())
            put("TZ", "UTC")
            put("AUTO_UPDATE", "false")
            if (hostNetwork) {
                // Host networking has no port publishing: pass the port and loopback-only bind.
                put("RUN_OPTS", "-p ${connection.port} -z")
            }
        }
        return ContainerSpec(
            name = JackettContainers.jackettName(connection.id),
            image = connection.image,
            labels = mapOf(
                JackettContainers.MANAGED_LABEL to JackettContainers.JACKETT_LABEL_VALUE,
                JackettContainers.CONNECTION_LABEL to connection.id,
                JackettContainers.HOST_NETWORK_LABEL to hostNetwork.toString(),
            ),
            environment = environment,
            ports = if (hostNetwork) {
                emptyList()
            } else {
                listOf(
                    PortBinding(
                        hostIp = "127.0.0.1",
                        hostPort = connection.port,
                        containerPort = DockerJackettConnection.DEFAULT_CONTAINER_PORT,
                    ),
                )
            },
            mounts = listOf(
                MountPoint(configDirectory(connection), DockerJackettConnection.CONFIG_IN_CONTAINER),
            ),
            restartPolicy = "no",
            removeOnExit = true,
            network = if (hostNetwork) "host" else network,
            extraHosts = extraHosts,
        )
    }

    fun flareSolverrSpec(connection: DockerJackettConnection, hostNetwork: Boolean): ContainerSpec {
        val fs = connection.flareSolverr
        val network = JackettContainers.networkName(connection.id)
        val tmpfsMb = fs.tmpfsMb.coerceAtLeast(16)
        val environment = buildMap {
            put("LOG_LEVEL", "info")
            put("PORT", if (hostNetwork) fs.port.toString() else FlareSolverrConfig.CONTAINER_PORT.toString())
            if (hostNetwork) {
                // Keep the host-network FlareSolverr bound to loopback, not exposed on LAN.
                put("HOST", "127.0.0.1")
            }
        }
        return ContainerSpec(
            name = JackettContainers.flareSolverrName(connection.id),
            image = fs.image,
            labels = mapOf(
                JackettContainers.MANAGED_LABEL to JackettContainers.FLARESOLVERR_LABEL_VALUE,
                JackettContainers.CONNECTION_LABEL to connection.id,
                JackettContainers.TMPFS_MB_LABEL to tmpfsMb.toString(),
                JackettContainers.HOST_NETWORK_LABEL to hostNetwork.toString(),
            ),
            environment = environment,
            ports = if (hostNetwork) {
                emptyList()
            } else {
                listOf(
                    PortBinding(
                        hostIp = "127.0.0.1",
                        hostPort = fs.port,
                        containerPort = FlareSolverrConfig.CONTAINER_PORT,
                    ),
                )
            },
            restartPolicy = "no",
            removeOnExit = true,
            tmpfs = listOf("/tmp:size=${tmpfsMb}M,mode=1777"),
            network = if (hostNetwork) "host" else network,
        )
    }

    fun jackettDrifted(
        snapshot: ContainerSnapshot,
        connection: DockerJackettConnection,
        hostNetwork: Boolean,
    ): Boolean {
        val mount = MountPoint(configDirectory(connection), DockerJackettConnection.CONFIG_IN_CONTAINER)
        val expectedHostNetwork = hostNetwork.toString()
        if (snapshot.labels[JackettContainers.HOST_NETWORK_LABEL] != expectedHostNetwork) return true
        val networkDrifted = if (hostNetwork) {
            false
        } else {
            val port = PortBinding(
                hostIp = "127.0.0.1",
                hostPort = connection.port,
                containerPort = DockerJackettConnection.DEFAULT_CONTAINER_PORT,
            )
            val network = JackettContainers.networkName(connection.id)
            !snapshot.portBindings.contains(port) || (snapshot.networks.isNotEmpty() && network !in snapshot.networks)
        }
        val expectedRunOpts = if (hostNetwork) "-p ${connection.port} -z" else null
        val runOptsChanged = snapshot.environment.isNotEmpty() && snapshot.environment["RUN_OPTS"] != expectedRunOpts
        return snapshot.image != connection.image ||
            !snapshot.mountPoints.contains(mount) ||
            networkDrifted ||
            runOptsChanged ||
            (
                snapshot.environment.isNotEmpty() &&
                    (
                        snapshot.environment["PUID"] != connection.puid.toString() ||
                            snapshot.environment["PGID"] != connection.pgid.toString()
                        )
                )
    }

    fun flareSolverrDrifted(
        snapshot: ContainerSnapshot,
        connection: DockerJackettConnection,
        hostNetwork: Boolean,
    ): Boolean {
        val fs = connection.flareSolverr
        val network = JackettContainers.networkName(connection.id)
        val port = PortBinding(
            hostIp = "127.0.0.1",
            hostPort = fs.port,
            containerPort = FlareSolverrConfig.CONTAINER_PORT,
        )
        val tmpfsMb = fs.tmpfsMb.coerceAtLeast(16)
        // Docker's inspect representation of --tmpfs differs across versions, so the
        // desired size travels as our own label instead of being parsed back from it.
        val tmpfsChanged = snapshot.labels[JackettContainers.TMPFS_MB_LABEL]?.toIntOrNull() != tmpfsMb
        val expectedPort = if (hostNetwork) fs.port.toString() else FlareSolverrConfig.CONTAINER_PORT.toString()
        val portChanged = snapshot.environment.isNotEmpty() && snapshot.environment["PORT"] != expectedPort
        val networkChanged = if (hostNetwork) {
            snapshot.labels[JackettContainers.HOST_NETWORK_LABEL] != "true"
        } else {
            snapshot.labels[JackettContainers.HOST_NETWORK_LABEL] == "true" ||
                !snapshot.portBindings.contains(port) ||
                (snapshot.networks.isNotEmpty() && network !in snapshot.networks)
        }
        return snapshot.image != fs.image ||
            networkChanged ||
            tmpfsChanged ||
            portChanged
    }
}
