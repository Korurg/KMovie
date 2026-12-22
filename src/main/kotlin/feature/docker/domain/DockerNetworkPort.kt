package com.github.korurg.feature.docker.domain

/** One-off Docker commands and user-defined networks. */
interface DockerNetworkPort {
    /** Runs a one-off container and waits for its result. */
    suspend fun runOnce(image: String, entrypoint: List<String>, timeoutSeconds: Long = 60): ExecResult

    /** Creates a user-defined network when it does not exist yet. */
    suspend fun ensureNetwork(name: String)

    /** Removes a user-defined network, ignoring a missing one. */
    suspend fun removeNetwork(name: String)
}
