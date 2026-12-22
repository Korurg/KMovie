package com.github.korurg.feature.docker

import com.github.korurg.feature.docker.client.DockerCli
import com.github.korurg.feature.docker.client.logs
import com.github.korurg.feature.docker.client.remove
import com.github.korurg.feature.docker.client.run
import com.github.korurg.feature.docker.client.start
import com.github.korurg.feature.docker.client.stop
import com.github.korurg.feature.docker.domain.ContainerSnapshot
import com.github.korurg.feature.docker.domain.ContainerSpec
import com.github.korurg.feature.docker.domain.DockerNetworkPort
import com.github.korurg.feature.docker.domain.DockerProblem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json

/** Public Docker scenario API over the CLI client. */
class DockerService(internal val cli: DockerCli) : DockerNetworkPort by cli {
    constructor(
        json: Json,
        dockerBinary: String = "docker",
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(DockerCli(json, dockerBinary, ioDispatcher))

    /** Checks that the CLI exists and the daemon answers. */
    suspend fun available(): Boolean = cli.available()

    /** Why Docker is unusable, or `null` when it is fine. */
    suspend fun unavailableReason(): DockerProblem? = cli.unavailableReason()

    /** Whether an image is already present locally. */
    suspend fun imagePresent(image: String): Boolean = cli.imagePresent(image)

    /** `docker pull` with line-by-line progress. */
    fun pull(image: String): Flow<String> = cli.pull(image)

    /** Decoded `docker inspect`, or `null` when there is no such container. */
    suspend fun inspect(name: String): ContainerSnapshot? = cli.inspect(name)

    /** Creates a detached container from [spec]. */
    suspend fun run(spec: ContainerSpec) = cli.run(spec)

    /** Starts an existing container. */
    suspend fun start(name: String) = cli.start(name)

    /** Stops a container gracefully. */
    suspend fun stop(name: String) = cli.stop(name)

    /** Removes a container forcefully. */
    suspend fun remove(name: String) = cli.remove(name)

    /** Container log tail, for diagnosing startup failures. */
    suspend fun logs(name: String, tail: Int = 60): String = cli.logs(name, tail)
}
