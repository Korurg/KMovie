package com.github.korurg.feature.jackett.domain

/** FlareSolverr settings of one Docker Jackett connection. */
data class FlareSolverrSettingsUi(
    /** Whether enabled. */
    val enabled: Boolean = false,
    /** Mode. */
    val mode: FlareSolverrModeUi = FlareSolverrModeUi.DOCKER,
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

        /** Config URL. */
        const val CONFIG_URL = "http://127.0.0.1:8191"
    }
}
