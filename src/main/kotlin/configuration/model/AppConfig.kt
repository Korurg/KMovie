package com.github.korurg.configuration.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class AppConfig(
    /** Data root the other paths are relative to. */
    val paths: AppPaths = AppPaths(),
    /** General config. */
    val generalConfig: GeneralConfig = GeneralConfig(),
    /**
     * The old spelling of the section, kept for reading a config written before the
     * rename. It is folded into [jackettConfig] on load and never written back.
     */
    @OptIn(ExperimentalSerializationApi::class)
    @JsonNames("jacketConfig")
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
