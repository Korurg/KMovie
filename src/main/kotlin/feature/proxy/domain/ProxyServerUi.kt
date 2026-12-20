package com.github.korurg.feature.proxy.domain

/** The proxy server model the settings screen edits. */
data class ProxyServerUi(
    /** Identifier. */
    val id: String,
    /** Label. */
    val label: String = "",
    /** Type. */
    val type: String = ProxyServerSpec.TYPE_HTTP,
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
    /** What the settings list shows when the user gave no name of their own. */
    val displayName: String
        get() = label.takeIf { it.isNotBlank() } ?: "$host:$port"

    companion object {
        /** Default port of a new HTTP proxy entry. */
        const val DEFAULT_PORT = 8080

        /** Proxy schemes the client engine can actually use. */
        val TYPES = ProxyServerSpec.TYPES
    }
}
