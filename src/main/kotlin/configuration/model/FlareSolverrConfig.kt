package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

/**
 * FlareSolverr attached to a Docker Jackett connection.
 *
 * FlareSolverr is configured only through its container environment/CLI, so the app
 * either runs a container of its own or connects to an externally managed URL and
 * writes that URL into Jackett's ServerConfig.json.
 */
@Serializable
data class FlareSolverrConfig(
    val enabled: Boolean = false,
    val mode: FlareSolverrMode = FlareSolverrMode.DOCKER,
    val image: String = DEFAULT_IMAGE,
    val port: Int = DEFAULT_PORT,
    val url: String = "",
    /** Size of the in-container tmpfs mount for /tmp, in MiB. */
    val tmpfsMb: Int = DEFAULT_TMPFS_MB,
) {
    companion object {
        const val DEFAULT_IMAGE = "ghcr.io/flaresolverr/flaresolverr:latest"
        const val DEFAULT_PORT = 8191
        const val DEFAULT_TMPFS_MB = 256
        const val CONTAINER_PORT = 8191
        const val CONFIG_URL = "http://127.0.0.1:8191"
    }
}
