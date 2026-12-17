package com.github.korurg.feature.docker.domain

/** Exit code and combined output of one `docker` invocation. */
data class ExecResult(
    /** Exit code. */
    val exitCode: Int,
    /** Output. */
    val output: String,
)
