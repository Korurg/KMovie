package com.github.korurg.feature.docker.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One entry of the `Mounts` array of `docker inspect`. */
@Serializable
data class DockerInspectMount(
    /** Host path. */
    @SerialName("Source") val source: String? = null,
    /** Container path. */
    @SerialName("Destination") val destination: String? = null,
)
