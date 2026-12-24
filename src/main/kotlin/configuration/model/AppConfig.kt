package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

@Serializable
data class AppConfig(
    /** Schema version of this file, bumped with every incompatible config change. */
    val version: Int = CURRENT_VERSION,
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
    /** AI config. */
    val aiConfig: AiConfig = AiConfig(),
    /** Application update config. */
    val updateConfig: UpdateConfig = UpdateConfig(),
) {
    companion object {
        /** Schema version written by this build. */
        const val CURRENT_VERSION = 1
    }
}
