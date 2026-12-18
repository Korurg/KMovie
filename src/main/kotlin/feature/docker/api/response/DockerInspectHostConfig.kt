package com.github.korurg.feature.docker.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The `HostConfig` subset `docker inspect` reports port bindings in. */
@Serializable
data class DockerInspectHostConfig(
    /** Published ports keyed by `containerPort/protocol`. */
    @SerialName("PortBindings")
    val portBindings: Map<String, List<DockerInspectPortBinding>?>? = null,
)
