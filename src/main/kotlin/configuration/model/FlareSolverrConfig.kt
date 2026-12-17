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
    /** Whether enabled. */
    val enabled: Boolean = false,
    /** Mode. */
    val mode: FlareSolverrMode = FlareSolverrMode.DOCKER,
    /** Image. */
    val image: String = DEFAULT_IMAGE,
    /** Port. */
    val port: Int = DEFAULT_PORT,
    /** URL. */
    val url: String = "",
    /** Size of the in-container tmpfs mount for /tmp, in MiB. */
    val tmpfsMb: Int = DEFAULT_TMPFS_MB,
) {
    companion object {
        /** Default image. */
        const val DEFAULT_IMAGE = "ghcr.io/flaresolverr/flaresolverr:latest"

        /** Default port. */
        const val DEFAULT_PORT = 8191

        /** Default tmpfs MB. */
        const val DEFAULT_TMPFS_MB = 256

        /** Container port. */
        const val CONTAINER_PORT = 8191

        /** Config URL. */
        const val CONFIG_URL = "http://127.0.0.1:8191"
    }
}
