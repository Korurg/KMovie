package com.github.korurg.feature.docker.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The `NetworkSettings` section of `docker inspect`. */
@Serializable
data class DockerInspectNetworkSettings(
    /** Attached networks keyed by network name. */
    @SerialName("Networks") val networks: Map<String, DockerInspectNetwork?>? = null,
)
