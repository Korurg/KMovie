package com.github.korurg.feature.docker.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One published port entry of `HostConfig.PortBindings`. */
@Serializable
data class DockerInspectPortBinding(
    /** Host interface address. */
    @SerialName("HostIp") val hostIp: String? = null,
    /** Host port number as a string. */
    @SerialName("HostPort") val hostPort: String? = null,
)
