package com.github.korurg.feature.proxy.domain

/**
 * The proxy server data the routing layer needs.
 *
 * [type] keeps its unknown-value tolerance: anything but `SOCKS5` is an HTTP proxy, so a
 * config written by a newer version still loads.
 */
data class ProxyServerSpec(
    /** Identifier. */
    val id: String,
    /** Label. */
    val label: String = "",
    /** Type. */
    val type: String = TYPE_HTTP,
    /** Host. */
    val host: String,
    /** Port. */
    val port: Int,
    /** Username. */
    val username: String = "",
    /** Password. */
    val password: String = "",
    /** Switched off keeps the entry and its settings but takes it out of rotation. */
    val enabled: Boolean = true,
) {
    /** Whether the server uses the SOCKS5 protocol. */
    val isSocks: Boolean
        get() = type.equals(TYPE_SOCKS5, ignoreCase = true)

    /** What the settings list shows when the user gave no name of their own. */
    val displayName: String
        get() = label.takeIf { it.isNotBlank() } ?: "$host:$port"

    companion object {
        /** Type HTTP. */
        const val TYPE_HTTP = "HTTP"

        /** Type socks5. */
        const val TYPE_SOCKS5 = "SOCKS5"

        /** Proxy schemes the client engine can actually use. */
        val TYPES = listOf(TYPE_HTTP, TYPE_SOCKS5)
    }
}
