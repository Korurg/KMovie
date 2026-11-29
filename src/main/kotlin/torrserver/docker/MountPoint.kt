package com.github.korurg.torrserver.docker

/** Mount point as `host:container`. */
data class MountPoint(val source: String, val destination: String)
