package com.github.korurg.feature.jackett.exception

/** Every configured Jackett connection failed; the detail carries the last failure. */
class JackettAllUnavailableException(detail: String? = null) : IllegalStateException(detail.orEmpty())
