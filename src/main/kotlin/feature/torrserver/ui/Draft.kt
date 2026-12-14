package com.github.korurg.feature.torrserver.ui

import com.github.korurg.configuration.model.TorrServerConfig
import java.util.Locale

/** Form draft: numbers are strings so a field can be emptied while typing. */
internal data class Draft(
    val manageContainer: Boolean,
    val image: String,
    val port: String,
    val cachePerTorrent: String,
    val cacheGlobal: String,
    val lifetime: String,
    val deleteOlderThanDays: String,
    val seeding: Boolean,
    val cachePath: String,
    val configPath: String,
) {
    companion object {
        fun from(cfg: TorrServerConfig) = Draft(
            manageContainer = cfg.manageContainer,
            image = cfg.image,
            port = cfg.port.toString(),
            cachePerTorrent = String.format(Locale.ROOT, "%.0f", cfg.cachePerTorrentBytes / GIB),
            cacheGlobal = String.format(Locale.ROOT, "%.0f", cfg.cacheGlobalBytes / GIB),
            lifetime = cfg.torrentLifetimeSeconds.toString(),
            deleteOlderThanDays = cfg.deleteOlderThanDays.toString(),
            seeding = cfg.seedingEnabled,
            cachePath = cfg.cachePath,
            configPath = cfg.configPath,
        )
    }
}
