package com.github.korurg.feature.jackett

import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.jackett.domain.JackettProxyConfig

/** Maps a configured proxy to what a Jackett container can actually reach. */
object JackettProxyRules {
    /** Host gateway. */
    const val HOST_GATEWAY = "host.docker.internal"

    /** On Linux the host namespace lets the container reach a proxy bound to host loopback. */
    fun supportsHostNetwork(): Boolean = System.getProperty("os.name").orEmpty().lowercase().contains("linux")

    fun toConfig(proxy: ProxyServer, hostNetwork: Boolean = false, preferHttp: Boolean = false): JackettProxyConfig {
        val useSocks = proxy.isSocks && !preferHttp
        return JackettProxyConfig(
            host = if (hostNetwork) loopbackHost(proxy.host) else translateHost(proxy.host),
            port = proxy.port,
            type = if (useSocks) JackettProxyConfig.TYPE_SOCKS5 else JackettProxyConfig.TYPE_HTTP,
            username = proxy.username,
            password = proxy.password,
        )
    }

    /** Inside the container loopback points at the container itself, not the host. */
    fun translateHost(host: String): String {
        val trimmed = host.trim()
        return if (isLoopback(trimmed)) HOST_GATEWAY else trimmed
    }

    private fun loopbackHost(host: String): String {
        val trimmed = host.trim()
        return if (isLoopback(trimmed)) "127.0.0.1" else trimmed
    }

    fun isLoopback(host: String): Boolean {
        val normalized = host.lowercase().removePrefix("[").removeSuffix("]")
        return normalized == "localhost" || normalized == "::1" || normalized.startsWith("127.")
    }
}
