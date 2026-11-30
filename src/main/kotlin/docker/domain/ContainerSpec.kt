package com.github.korurg.docker.domain

/** Arguments of `docker run` for TorrServer. */
data class ContainerSpec(
    val name: String,
    val image: String,
    val port: Int,
    val configPathOnHost: String,
    val configPathInContainer: String,
    val cachePathOnHost: String,
    val cachePathInContainer: String,
)
