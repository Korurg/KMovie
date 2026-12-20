package com.github.korurg.feature.torrserver.domain

import java.util.Locale

/** Form draft: numbers are strings so a field can be emptied while typing. */
data class Draft(
    /** Manage container. */
    val manageContainer: Boolean,
    /** Image. */
    val image: String,
    /** Port. */
    val port: String,
    /** Cache per torrent. */
    val cachePerTorrent: String,
    /** Cache global. */
    val cacheGlobal: String,
    /** Lifetime. */
    val lifetime: String,
    /** Delete older than days. */
    val deleteOlderThanDays: String,
    /** Seeding. */
    val seeding: Boolean,
    /** Cache path. */
    val cachePath: String,
    /** Config path. */
    val configPath: String,
) {
    companion object {
        fun from(cfg: TorrServerSettingsData) = Draft(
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

        fun default(): Draft = from(TorrServerSettingsData())
    }
}
