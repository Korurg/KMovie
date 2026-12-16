package com.github.korurg.feature.docker.domain

/** Snapshot of a container from `docker inspect`. */
data class ContainerSnapshot(
    val id: String,
    val image: String,
    val running: Boolean,
    val status: String,
    val mountPoints: List<MountPoint>,
    val portBindings: List<PortBinding>,
    val labels: Map<String, String>,
    val networks: List<String> = emptyList(),
    val environment: Map<String, String> = emptyMap(),
)
