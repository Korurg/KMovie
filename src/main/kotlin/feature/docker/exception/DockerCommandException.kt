package com.github.korurg.feature.docker.exception

/** Docker rejected a command. */
class DockerCommandException(val command: List<String>, val exitCode: Int, val output: String) :
    RuntimeException("${command.joinToString(" ")} failed ($exitCode): ${output.trim()}")
