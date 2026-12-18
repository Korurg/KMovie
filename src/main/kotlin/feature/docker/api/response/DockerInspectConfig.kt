package com.github.korurg.feature.docker.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The `Config` section of `docker inspect`. */
@Serializable
data class DockerInspectConfig(
    /** Image reference. */
    @SerialName("Image") val image: String = "",
    /** Container labels. */
    @SerialName("Labels") val labels: Map<String, String>? = null,
    /** Environment entries as `KEY=VALUE`. */
    @SerialName("Env") val env: List<String>? = null,
)
