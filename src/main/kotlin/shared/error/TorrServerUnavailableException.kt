package com.github.korurg.shared.error

/** TorrServer does not answer: not running, port is busy or the container is still starting. */
class TorrServerUnavailableException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
