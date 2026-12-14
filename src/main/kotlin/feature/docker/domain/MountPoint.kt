package com.github.korurg.feature.docker.domain

/** Mount point as `host:container`. */
data class MountPoint(val source: String, val destination: String)
