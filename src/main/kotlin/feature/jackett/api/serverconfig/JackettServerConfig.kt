package com.github.korurg.feature.jackett.api.serverconfig

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Known fields of Jackett's `ServerConfig.json`; unknown fields are ignored on read. */
@Serializable
data class JackettServerConfig(
    /** Jackett API key. */
    @SerialName("APIKey") val apiKey: String = "",
    /** FlareSolverr URL configured in Jackett. */
    @SerialName("FlareSolverrUrl") val flareSolverrUrl: String = "",
    /** Proxy type, absent means HTTP. */
    @SerialName("ProxyType") val proxyType: Int? = null,
    /** Proxy host. */
    @SerialName("ProxyUrl") val proxyUrl: String = "",
    /** Proxy port. */
    @SerialName("ProxyPort") val proxyPort: Int? = null,
    /** Proxy username. */
    @SerialName("ProxyUsername") val proxyUsername: String = "",
    /** Proxy password. */
    @SerialName("ProxyPassword") val proxyPassword: String = "",
)
