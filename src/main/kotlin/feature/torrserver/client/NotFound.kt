package com.github.korurg.feature.torrserver.client

/** Marker for "404 = no such object"; never escapes the client package. */
internal class NotFound(cause: Throwable? = null) : RuntimeException(cause)
