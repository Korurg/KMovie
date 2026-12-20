package com.github.korurg.feature.jackett.exception

/** A Jackett connection or its Docker container could not be prepared. */
class JackettDockerException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
