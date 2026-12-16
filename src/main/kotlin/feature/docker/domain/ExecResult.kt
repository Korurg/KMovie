package com.github.korurg.feature.docker.domain

/** Exit code and combined output of one `docker` invocation. */
data class ExecResult(val exitCode: Int, val output: String)
