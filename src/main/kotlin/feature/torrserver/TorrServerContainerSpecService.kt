package com.github.korurg.feature.torrserver

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.TorrServerConfig
import com.github.korurg.feature.docker.domain.ContainerSnapshot
import com.github.korurg.feature.docker.domain.ContainerSpec
import com.github.korurg.feature.docker.domain.MountPoint
import com.github.korurg.feature.docker.domain.PortBinding
import com.github.korurg.feature.torrserver.domain.TorrServerContainer
import com.github.korurg.feature.torrserver.domain.TorrServerServicePaths
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Builds the TorrServer container specification and detects drift from it. */
class TorrServerContainerSpecService(
    private val configuration: ConfigurationService,
    /** Dispatcher used by the container lifecycle service. */
    val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /** Container spec for [cfg]. */
    fun containerSpec(cfg: TorrServerConfig): ContainerSpec = ContainerSpec(
        name = TorrServerContainer.NAME,
        image = cfg.image,
        labels = mapOf(TorrServerContainer.MANAGED_LABEL to TorrServerContainer.MANAGED_LABEL_VALUE),
        // The TorrServer image reads its settings from these variables: the port and
        // both folders inside the container are its own convention, not Docker's.
        // No TS_DONTKILL here: the image turns SIGTERM into `/shutdown` only when it
        // is unset, and the container is stopped with SIGTERM on exit.
        environment = mapOf(
            "TS_PORT" to cfg.port.toString(),
            "TS_CONF_PATH" to TorrServerServicePaths.CONFIG_IN_CONTAINER,
            "TS_TORR_DIR" to TorrServerServicePaths.CACHE_IN_CONTAINER,
        ),
        ports = listOf(PortBinding(hostIp = "127.0.0.1", hostPort = cfg.port, containerPort = cfg.port)),
        mounts = listOf(
            MountPoint(configuration.paths.resolve(cfg.configPath), TorrServerServicePaths.CONFIG_IN_CONTAINER),
            MountPoint(configuration.paths.resolve(cfg.cachePath), TorrServerServicePaths.CACHE_IN_CONTAINER),
        ),
        // Otherwise the daemon restarts TorrServer after kmovie has exited.
        restartPolicy = "no",
        removeOnExit = true,
    )

    /** A meaningful difference from the running container: image, port or mounts. */
    fun drifted(snapshot: ContainerSnapshot, cfg: TorrServerConfig): Boolean = snapshot.image != cfg.image ||
        !snapshot.portBindings.contains(
            PortBinding(hostIp = "127.0.0.1", hostPort = cfg.port, containerPort = cfg.port),
        ) ||
        !snapshot.mountPoints.contains(
            MountPoint(
                configuration.paths.resolve(cfg.configPath),
                TorrServerServicePaths.CONFIG_IN_CONTAINER,
            ),
        ) ||
        !snapshot.mountPoints.contains(
            MountPoint(
                configuration.paths.resolve(cfg.cachePath),
                TorrServerServicePaths.CACHE_IN_CONTAINER,
            ),
        )
}
