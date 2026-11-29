package com.github.korurg.torrserver.exception

/** TorrServer does not answer: not running, port is busy or the container is still starting. */
class TorrServerUnavailableException(message: String, cause: Throwable? = null) :
    RuntimeException(message, cause)
