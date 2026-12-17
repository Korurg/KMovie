package com.github.korurg.configuration.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Local Jackett in a Docker container managed by kmovie. */
@Serializable
@SerialName("docker")
data class DockerJackettConnection(
    override val id: String,
    override val name: String = "Jackett",
    /** Image. */
    val image: String = DEFAULT_IMAGE,
    /** Port. */
    val port: Int = DEFAULT_PORT,
    /** Config folder on the host, relative to [AppPaths.root] unless absolute. */
    val configPath: String = "",
    /** PUID. */
    val puid: Int = DEFAULT_PUID,
    /** PGID. */
    val pgid: Int = DEFAULT_PGID,
    /** Flare solverr. */
    val flareSolverr: FlareSolverrConfig = FlareSolverrConfig(),
    /** Whether Jackett's own tracker requests go through one of the configured proxies. */
    val useProxy: Boolean = false,
    /** Id of the chosen proxy from the app's proxy list; `null` means the first usable one. */
    val proxyServerId: String? = null,
    override val indexerPriority: IndexerPriorityConfig = IndexerPriorityConfig(),
) : JackettConnection {
    /** Stable folder even when the stored value is blank, so two connections never share it. */
    val resolvedConfigPath: String
        get() = configPath.ifBlank { "jackett/$id/config" }

    companion object {
        /** Default image. */
        const val DEFAULT_IMAGE = "lscr.io/linuxserver/jackett:latest"

        /** Default port. */
        const val DEFAULT_PORT = 9117

        /** Default PUID. */
        const val DEFAULT_PUID = 1000

        /** Default PGID. */
        const val DEFAULT_PGID = 1000

        /** Default container port. */
        const val DEFAULT_CONTAINER_PORT = 9117

        /** Config in container. */
        const val CONFIG_IN_CONTAINER = "/config"
    }
}
