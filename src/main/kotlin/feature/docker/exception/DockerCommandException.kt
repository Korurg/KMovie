package com.github.korurg.feature.docker.exception

/** Docker rejected a command. */
class DockerCommandException(
    /** Command. */
    val command: List<String>,
    /** Exit code. */
    val exitCode: Int,
    /** Output. */
    val output: String,
) : RuntimeException("${command.joinToString(" ")} failed ($exitCode): ${output.trim()}")
