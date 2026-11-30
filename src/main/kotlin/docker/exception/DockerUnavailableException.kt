package com.github.korurg.docker.exception

/** Docker is missing, the daemon is down or the socket is not accessible. */
class DockerUnavailableException(message: String, cause: Throwable? = null) :
    RuntimeException(message, cause)
