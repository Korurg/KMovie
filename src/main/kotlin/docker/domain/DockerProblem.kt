package com.github.korurg.docker.domain

/** Docker problem: a localization key plus an optional raw detail from the CLI. */
data class DockerProblem(val messageKey: String, val detail: String?)
