package com.github.korurg.feature.docker.domain

/** A published port: the interface and host port on this side, the port inside the container. */
data class PortBinding(
    /** Host IP. */
    val hostIp: String,
    /** Host port. */
    val hostPort: Int,
    /** Container port. */
    val containerPort: Int,
)
