package com.github.korurg.feature.docker.client

import com.github.korurg.feature.docker.exception.DockerCommandException

/** Creates a user-defined network when it does not exist yet. */
suspend fun DockerCli.ensureNetwork(name: String) {
    val inspect = exec(listOf(dockerBinary, "network", "inspect", name))
    if (inspect.exitCode == 0) return
    val args = listOf(dockerBinary, "network", "create", name)
    val result = exec(args)
    if (result.exitCode != 0) throw DockerCommandException(args, result.exitCode, result.output)
}

suspend fun DockerCli.removeNetwork(name: String) {
    val args = listOf(dockerBinary, "network", "rm", name)
    val result = exec(args)
    if (result.exitCode != 0 && !result.output.contains("No such network", true)) {
        throw DockerCommandException(args, result.exitCode, result.output)
    }
}
