package com.github.korurg.feature.docker.domain

/** Snapshot of a container from `docker inspect`. */
data class ContainerSnapshot(
    /** Identifier. */
    val id: String,
    /** Image. */
    val image: String,
    /** Whether running. */
    val running: Boolean,
    /** Status. */
    val status: String,
    /** Mount points. */
    val mountPoints: List<MountPoint>,
    /** Port bindings. */
    val portBindings: List<PortBinding>,
    /** Labels. */
    val labels: Map<String, String>,
    /** Networks. */
    val networks: List<String> = emptyList(),
    /** Environment. */
    val environment: Map<String, String> = emptyMap(),
)
