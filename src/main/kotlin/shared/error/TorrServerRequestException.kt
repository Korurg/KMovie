package com.github.korurg.shared.error

/** The server rejected a well-formed request. */
class TorrServerRequestException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
