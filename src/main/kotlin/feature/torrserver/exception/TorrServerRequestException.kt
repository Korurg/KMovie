package com.github.korurg.feature.torrserver.exception

/** The server rejected a well-formed request. */
class TorrServerRequestException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
