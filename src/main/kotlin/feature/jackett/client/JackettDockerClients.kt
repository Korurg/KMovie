package com.github.korurg.feature.jackett.client

/** Clients a Docker-managed Jackett connection talks to. */
data class JackettDockerClients(
    /** Native client. */
    val nativeClient: JackettNativeClient,
    /** Flare solverr client. */
    val flareSolverrClient: FlareSolverrClient,
    /** Server config file. */
    val serverConfigFile: JackettServerConfigFile,
)
