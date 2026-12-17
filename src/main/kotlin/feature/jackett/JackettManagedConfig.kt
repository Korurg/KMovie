package com.github.korurg.feature.jackett

import com.github.korurg.feature.jackett.domain.JackettProxyConfig

/** Desired managed configuration of one Jackett connection. */
data class JackettManagedConfig(
    /** Desired URL. */
    val desiredUrl: String,
    /** Desired proxy. */
    val desiredProxy: JackettProxyConfig?,
    /** Whether host network. */
    val hostNetwork: Boolean,
)
