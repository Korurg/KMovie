package com.github.korurg.feature.proxy.domain

/** One row of the availability panel: an address and what each route made of it. */
data class AddressHealth(
    /** Target. */
    val target: ProbeTarget,
    /** Whether direct. */
    val direct: Reachability,
    /** Empty for a direct-only target: no proxy could ever reach it. */
    val viaProxy: Map<String, Reachability>,
)
