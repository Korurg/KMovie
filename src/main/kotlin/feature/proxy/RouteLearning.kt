package com.github.korurg.feature.proxy

import kotlinx.serialization.Serializable

/** Which route answered a host last time, persisted so a restart is not slow again. */
@Serializable
data class RouteLearning(
    val direct: Boolean = false,
    val proxyId: String? = null,
    val learnedAt: Long = 0,
)
