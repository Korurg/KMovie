package com.github.korurg.feature.jackett.domain

/** One Jackett connection as shown and edited in the settings screen. */
sealed interface JackettConnectionUi {
    /** Identifier. */
    val id: String

    /** Name. */
    val name: String

    /** Indexer priority. */
    val indexerPriority: IndexerPriorityUi

    /** Web interface address a browser should open. */
    val webUrl: String

    /** A remote Jackett instance. */
    data class Remote(
        override val id: String,
        override val name: String = "",
        /** URL. */
        val url: String = "",
        /** API key. */
        val apiKey: String = "",
        override val indexerPriority: IndexerPriorityUi = IndexerPriorityUi(),
    ) : JackettConnectionUi {
        override val webUrl: String get() = url.trim().trimEnd('/')

        /** Never print credentials. */
        override fun toString(): String = "JackettConnectionUi.Remote(id=$id, url=$url)"
    }

    /** A local Jackett managed in a Docker container. */
    data class Docker(
        override val id: String,
        override val name: String = "Jackett",
        /** Image. */
        val image: String = DEFAULT_IMAGE,
        /** Port. */
        val port: Int = DEFAULT_PORT,
        /** Config folder on the host. */
        val configPath: String = "",
        /** PUID. */
        val puid: Int = DEFAULT_PUID,
        /** PGID. */
        val pgid: Int = DEFAULT_PGID,
        /** FlareSolverr. */
        val flareSolverr: FlareSolverrSettingsUi = FlareSolverrSettingsUi(),
        /** Whether Jackett's own requests go through a configured proxy. */
        val useProxy: Boolean = false,
        /** Id of the chosen proxy; `null` means the first usable one. */
        val proxyServerId: String? = null,
        override val indexerPriority: IndexerPriorityUi = IndexerPriorityUi(),
    ) : JackettConnectionUi {
        /** Stable folder even when the stored value is blank. */
        val resolvedConfigPath: String
            get() = configPath.ifBlank { "jackett/$id/config" }

        override val webUrl: String get() = "http://127.0.0.1:$port"

        companion object {
            /** Default image. */
            const val DEFAULT_IMAGE = "lscr.io/linuxserver/jackett:latest"

            /** Default port. */
            const val DEFAULT_PORT = 9117

            /** Default PUID. */
            const val DEFAULT_PUID = 1000

            /** Default PGID. */
            const val DEFAULT_PGID = 1000
        }
    }
}
