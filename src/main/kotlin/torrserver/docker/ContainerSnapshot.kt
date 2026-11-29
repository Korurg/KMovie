package com.github.korurg.torrserver.docker

/** Snapshot of a container from `docker inspect`. */
data class ContainerSnapshot(
    val id: String,
    val image: String,
    val running: Boolean,
    val status: String,
    val mountPoints: List<MountPoint>,
    val portBindings: List<String>,
    val managedByKm: Boolean,
)
