package com.github.korurg.feature.update.exception

/** An update step failed: network, HTTP, protocol or invalid release data. */
open class UpdateException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
