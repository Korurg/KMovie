package com.github.korurg.feature.docker.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One network attachment in `NetworkSettings.Networks`. */
@Serializable
data class DockerInspectNetwork(
    /** Assigned IP address. */
    @SerialName("IPAddress") val ipAddress: String = "",
    /** Network gateway. */
    @SerialName("Gateway") val gateway: String = "",
    /** Network identifier. */
    @SerialName("NetworkID") val networkId: String = "",
)
