package com.github.korurg.feature.docker.domain

/** Mount point as `host:container`. */
data class MountPoint(
    /** Source. */
    val source: String,
    /** Destination. */
    val destination: String,
)
