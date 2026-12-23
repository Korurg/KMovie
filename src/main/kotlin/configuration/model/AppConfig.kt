package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

@Serializable
data class AppConfig(
    /** Data root the other paths are relative to. */
    val paths: AppPaths = AppPaths(),
    /** General config. */
    val generalConfig: GeneralConfig = GeneralConfig(),
    /** Jackett config. */
    val jackettConfig: JackettConfig = JackettConfig.default(),
    /** Torr server config. */
    val torrServerConfig: TorrServerConfig = TorrServerConfig(),
    /** VLC config. */
    val vlcConfig: VlcConfig = VlcConfig(),
    /** TMDB config. */
    val tmdbConfig: TmdbConfig = TmdbConfig(),
    /** Proxy config. */
    val proxyConfig: ProxyConfig = ProxyConfig(),
    /** Recommendation config. */
    val recommendationConfig: RecommendationConfig = RecommendationConfig(),
    /** Application update config. */
    val updateConfig: UpdateConfig = UpdateConfig(),
)
