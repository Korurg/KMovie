package com.github.korurg.shared.error

/** Every configured Jackett connection failed; the detail carries the last failure. */
class JackettAllUnavailableException(detail: String? = null) : IllegalStateException(detail.orEmpty())
