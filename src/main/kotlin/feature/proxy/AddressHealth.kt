package com.github.korurg.feature.proxy

/** One row of the availability panel: an address and what each route made of it. */
data class AddressHealth(
    val target: ProbeTarget,
    val direct: Reachability,
    /** Empty for a direct-only target: no proxy could ever reach it. */
    val viaProxy: Map<String, Reachability>,
)
