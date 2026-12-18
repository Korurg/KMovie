package com.github.korurg.feature.docker.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One container entry of `docker inspect` output. */
@Serializable
data class DockerInspectItem(
    /** Identifier. */
    @SerialName("Id") val id: String = "",
    /** Container configuration. */
    @SerialName("Config") val config: DockerInspectConfig = DockerInspectConfig(),
    /** Runtime state. */
    @SerialName("State") val state: DockerInspectState = DockerInspectState(),
    /** Host-side configuration. */
    @SerialName("HostConfig") val hostConfig: DockerInspectHostConfig = DockerInspectHostConfig(),
    /** Mount points. */
    @SerialName("Mounts") val mounts: List<DockerInspectMount> = emptyList(),
    /** Network settings. */
    @SerialName("NetworkSettings") val networkSettings: DockerInspectNetworkSettings = DockerInspectNetworkSettings(),
)
