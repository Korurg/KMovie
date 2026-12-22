package com.github.korurg.feature.update.exception

/** The downloaded JAR does not match or cannot be checked against SHA256SUMS. */
class UpdateChecksumException(message: String, cause: Throwable? = null) : UpdateException(message, cause)
