package com.github.korurg.feature.proxy.ui

import com.github.korurg.feature.proxy.domain.Reachability
import com.github.korurg.shared.speed.SpeedResult

/** Pending and finished checks of one proxy server entry. */
data class ProxyServerCheckUiState(
    /** Last ping result. */
    val ping: Reachability? = null,
    /** Last speed result. */
    val speed: SpeedResult? = null,
    /** Whether a ping or speed check is running. */
    val busy: Boolean = false,
)
