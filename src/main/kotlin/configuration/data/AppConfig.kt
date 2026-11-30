package com.github.korurg.configuration.data

import kotlinx.serialization.Serializable

@Serializable
data class AppConfig(
    /** Data root the other paths are relative to. */
    val paths: AppPaths = AppPaths(),
    val generalConfig: GeneralConfig = GeneralConfig(),
    val jacketConfig: JackettConfig = JackettConfig(),
    val torrServerConfig: TorrServerConfig = TorrServerConfig(),
    val vlcConfig: VlcConfig = VlcConfig(),
    val tmdbConfig: TmdbConfig = TmdbConfig(),
    val proxyConfig: ProxyConfig = ProxyConfig(),
)
