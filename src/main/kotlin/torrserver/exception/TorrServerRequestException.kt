package com.github.korurg.torrserver.exception

/** The server rejected a well-formed request. */
class TorrServerRequestException(message: String) : RuntimeException(message)
