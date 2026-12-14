package com.github.korurg.feature.docker.domain

/** Arguments of `docker run` for one container. */
data class ContainerSpec(
    val name: String,
    val image: String,
    val labels: Map<String, String> = emptyMap(),
    val environment: Map<String, String> = emptyMap(),
    val ports: List<PortBinding> = emptyList(),
    val mounts: List<MountPoint> = emptyList(),
    val restartPolicy: String? = null,
    val removeOnExit: Boolean = false,
)
