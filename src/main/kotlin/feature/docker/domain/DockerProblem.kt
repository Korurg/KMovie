package com.github.korurg.feature.docker.domain

/** Docker problem: a localization key plus an optional raw detail from the CLI. */
data class DockerProblem(
    /** Message key. */
    val messageKey: String,
    /** Detail message. */
    val detail: String?,
)
