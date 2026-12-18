package com.github.korurg.feature.docker.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The `State` section of `docker inspect`. */
@Serializable
data class DockerInspectState(
    /** Whether the container is running. */
    @SerialName("Running") val running: Boolean = false,
    /** Lifecycle status text. */
    @SerialName("Status") val status: String = "",
)
