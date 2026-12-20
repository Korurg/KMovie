package com.github.korurg.feature.jackett.domain

/** A configured proxy as seen by Jackett's mapping rules, independent of the configuration model. */
data class JackettProxySource(
    /** Host. */
    val host: String,
    /** Port. */
    val port: Int,
    /** Whether the proxy speaks SOCKS5. */
    val isSocks: Boolean = false,
    /** Username. */
    val username: String = "",
    /** Password. */
    val password: String = "",
) {
    /** Never print credentials. */
    override fun toString(): String = "JackettProxySource(host=$host, port=$port, isSocks=$isSocks)"
}
