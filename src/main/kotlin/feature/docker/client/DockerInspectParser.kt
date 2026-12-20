package com.github.korurg.feature.docker.client

import com.github.korurg.feature.docker.api.response.DockerInspectItem
import com.github.korurg.feature.docker.domain.ContainerSnapshot
import com.github.korurg.feature.docker.domain.MountPoint
import com.github.korurg.feature.docker.domain.PortBinding
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.serialization.json.Json

private val logger = KotlinLogging.logger {}

/** Decodes `docker inspect` output into a [ContainerSnapshot]. */
class DockerInspectParser(private val json: Json) {

    fun parse(output: String, name: String): ContainerSnapshot? {
        val items = runCatching { json.decodeFromString<List<DockerInspectItem>>(output) }
            .onFailure { logger.error(it) { "docker: cannot parse inspect output for $name" } }
            .getOrNull() ?: return null
        val item = items.firstOrNull() ?: run {
            logger.error { "docker: unexpected inspect output for $name" }
            return null
        }
        return item.toSnapshot()
    }

    private fun DockerInspectItem.toSnapshot(): ContainerSnapshot = ContainerSnapshot(
        id = id,
        image = config.image,
        running = state.running,
        status = state.status,
        mountPoints = mounts.mapNotNull { mount ->
            val source = mount.source ?: return@mapNotNull null
            val destination = mount.destination ?: return@mapNotNull null
            MountPoint(source, destination)
        },
        portBindings = hostConfig.portBindings.orEmpty().mapNotNull { (containerPort, bindings) ->
            val binding = bindings.orEmpty().firstOrNull() ?: return@mapNotNull null
            val hostPort = binding.hostPort?.toIntOrNull() ?: return@mapNotNull null
            val port = containerPort.substringBefore('/').toIntOrNull() ?: return@mapNotNull null
            PortBinding(
                hostPort = hostPort,
                containerPort = port,
                hostIp = binding.hostIp.orEmpty(),
            )
        },
        labels = config.labels.orEmpty(),
        networks = networkSettings.networks?.keys?.toList().orEmpty(),
        environment = config.env.orEmpty().mapNotNull { entry ->
            val separator = entry.indexOf('=')
            if (separator <= 0) null else entry.substring(0, separator) to entry.substring(separator + 1)
        }.toMap(),
    )
}
