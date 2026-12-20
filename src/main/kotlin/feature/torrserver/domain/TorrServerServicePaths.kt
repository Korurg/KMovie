package com.github.korurg.feature.torrserver.domain

/** Container path conventions shared by the server settings and the container. */
object TorrServerServicePaths {
    /** Config in container. */
    const val CONFIG_IN_CONTAINER = "/opt/ts/config"

    /** Cache in container. */
    const val CACHE_IN_CONTAINER = "/opt/ts/torrents"
}
