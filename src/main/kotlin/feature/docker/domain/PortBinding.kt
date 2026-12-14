package com.github.korurg.feature.docker.domain

/** A published port: the interface and host port on this side, the port inside the container. */
data class PortBinding(
    val hostIp: String,
    val hostPort: Int,
    val containerPort: Int,
)
