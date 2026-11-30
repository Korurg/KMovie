package com.github.korurg.docker.domain

/** Mount point as `host:container`. */
data class MountPoint(val source: String, val destination: String)
