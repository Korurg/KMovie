package com.github.korurg.feature.proxy.domain

import kotlinx.serialization.Serializable

/** Which route answered a host last time, persisted so a restart is not slow again. */
@Serializable
data class RouteLearning(
    /** Whether direct. */
    val direct: Boolean = false,
    /** Proxy ID. */
    val proxyId: String? = null,
    /** Learned at. */
    val learnedAt: Long = 0,
)
