package com.github.korurg.feature.jackett.domain

/** Proxy settings kmovie writes into Jackett's `ServerConfig.json`. */
data class JackettProxyConfig(
    /** Host. */
    val host: String,
    /** Port. */
    val port: Int,
    /** Jackett `ProxyType` value: 0 HTTP, 1 SOCKS4, 2 SOCKS5. */
    val type: Int = TYPE_HTTP,
    /** Username. */
    val username: String = "",
    /** Password. */
    val password: String = "",
) {
    /** Derived from [type] so it can never disagree with what Jackett is written. */
    val socks: Boolean
        get() = type == TYPE_SOCKS5

    /** Never print credentials. */
    override fun toString(): String = "JackettProxyConfig(host=$host, port=$port, type=$type)"

    companion object {
        /** Type disabled. */
        const val TYPE_DISABLED = -1

        /** Type HTTP. */
        const val TYPE_HTTP = 0

        /** Type socks4. */
        const val TYPE_SOCKS4 = 1

        /** Type socks5. */
        const val TYPE_SOCKS5 = 2
    }
}
