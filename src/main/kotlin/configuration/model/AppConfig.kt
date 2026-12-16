package com.github.korurg.configuration.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class AppConfig(
    /** Data root the other paths are relative to. */
    val paths: AppPaths = AppPaths(),
    val generalConfig: GeneralConfig = GeneralConfig(),
    /**
     * The old spelling of the section, kept for reading a config written before the
     * rename. It is folded into [jackettConfig] on load and never written back.
     */
    @OptIn(ExperimentalSerializationApi::class)
    @JsonNames("jacketConfig")
    val jackettConfig: JackettConfig = JackettConfig.default(),
    val torrServerConfig: TorrServerConfig = TorrServerConfig(),
    val vlcConfig: VlcConfig = VlcConfig(),
    val tmdbConfig: TmdbConfig = TmdbConfig(),
    val proxyConfig: ProxyConfig = ProxyConfig(),
    val recommendationConfig: RecommendationConfig = RecommendationConfig(),
)
