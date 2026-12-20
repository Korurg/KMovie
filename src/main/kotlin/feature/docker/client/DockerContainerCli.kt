package com.github.korurg.feature.docker.client

import com.github.korurg.feature.docker.domain.ContainerSpec
import com.github.korurg.feature.docker.exception.DockerCommandException

suspend fun DockerCli.run(spec: ContainerSpec) {
    val args = runArguments(dockerBinary, spec)
    val result = exec(args, timeoutSeconds = 180)
    if (result.exitCode != 0) throw DockerCommandException(args, result.exitCode, result.output)
}

suspend fun DockerCli.start(name: String) {
    val args = listOf(dockerBinary, "start", name)
    val result = exec(args, timeoutSeconds = 60)
    if (result.exitCode != 0) throw DockerCommandException(args, result.exitCode, result.output)
}

/** `docker stop`: SIGTERM first, then SIGKILL after the grace period. */
suspend fun DockerCli.stop(name: String) {
    val args = listOf(dockerBinary, "stop", "-t", "15", name)
    val result = exec(args, timeoutSeconds = 40)
    if (result.exitCode != 0 && !result.output.contains("No such container", true)) {
        throw DockerCommandException(args, result.exitCode, result.output)
    }
}

suspend fun DockerCli.remove(name: String) {
    val args = listOf(dockerBinary, "rm", "-f", name)
    val result = exec(args, timeoutSeconds = 60)
    if (result.exitCode != 0 && !result.output.contains("No such container", true)) {
        throw DockerCommandException(args, result.exitCode, result.output)
    }
}

/** Container log tail, for diagnosing startup failures. */
suspend fun DockerCli.logs(name: String, tail: Int = 60): String =
    exec(listOf(dockerBinary, "logs", "--tail", tail.toString(), name)).output
