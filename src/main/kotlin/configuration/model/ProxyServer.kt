package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

/**
 * One proxy server.
 *
 * [type] is stored as a plain string instead of an enum so that a config written by a
 * newer version, carrying a proxy kind this build does not know, still loads: the
 * value is read with [isSocks] and anything else means an HTTP proxy.
 *
 * [password] is stored in `config.json` in clear text; the app has no keyring, and the
 * settings screen says so next to the field.
 */
@Serializable
data class ProxyServer(
    /** Identifier. */
    val id: String,
    /** Label. */
    val label: String = "",
    val type: String = TYPE_HTTP,
    /** Host. */
    val host: String,
    /** Port. */
    val port: Int,
    /** Username. */
    val username: String = "",
    val password: String = "",
    /** Switched off keeps the entry and its settings but takes it out of rotation. */
    val enabled: Boolean = true,
) {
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
