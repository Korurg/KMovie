package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

/**
 * Proxy routing preferences.
 *
 * [mode] decides the shape of a route, [servers] is the ordered list of candidates
 * (the order is the priority, so the router never has to sort), and [excludePatterns]
 * is the user's "never proxy these" list. Local addresses and TorrServer are excluded
 * by [com.github.korurg.feature.proxy.HostClassifier] regardless of this list, because a remote
 * proxy cannot reach them at all.
 *
 * The default is [ProxyMode.DIRECT_ONLY]: adding the feature must not silently move
 * existing users' traffic through a proxy they did not configure.
 */
@Serializable
data class ProxyConfig(
    val mode: ProxyMode = ProxyMode.DIRECT_ONLY,
    val servers: List<ProxyServer> = emptyList(),
    val excludePatterns: List<String> = emptyList(),
) {
    /** A server can be selected only when it is switched on, has an id, a host and a usable port. */
    val usableServers: List<ProxyServer>
        get() = servers.filter {
            it.enabled && it.id.isNotBlank() && it.host.isNotBlank() && it.port in 1..65535
        }

    fun serverById(id: String?): ProxyServer? = servers.firstOrNull { it.id == id }
}
