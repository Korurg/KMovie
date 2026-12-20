package com.github.korurg.feature.docker

import com.github.korurg.feature.docker.client.DockerCli
import com.github.korurg.feature.docker.client.ensureNetwork
import com.github.korurg.feature.docker.client.removeNetwork
import com.github.korurg.feature.docker.domain.ExecResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json

/** Docker network and one-off container operations used by integrations. */
class DockerNetworkService(
    json: Json,
    dockerBinary: String = "docker",
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val cli = DockerCli(json, dockerBinary, ioDispatcher)

    /** Runs a one-off container and waits for its result. */
    suspend fun runOnce(image: String, entrypoint: List<String>, timeoutSeconds: Long = 60): ExecResult =
        cli.runOnce(image, entrypoint, timeoutSeconds)

    /** Creates a user-defined network when it does not exist yet. */
    suspend fun ensureNetwork(name: String) = cli.ensureNetwork(name)

    /** Removes a user-defined network, ignoring a missing one. */
    suspend fun removeNetwork(name: String) = cli.removeNetwork(name)
}
