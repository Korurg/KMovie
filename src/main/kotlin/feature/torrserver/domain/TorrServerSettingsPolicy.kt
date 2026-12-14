package com.github.korurg.feature.torrserver.domain

import com.github.korurg.configuration.model.TorrServerConfig
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.api.response.TorrServerSettings

/** Settings kmovie applies to the server. */
fun desiredServerSettings(cfg: TorrServerConfig): TorrServerSettings = TorrServerSettings(
    CacheSize = cfg.cachePerTorrentBytes,
    UseDisk = true,
    TorrentsSavePath = TorrServerService.CACHE_IN_CONTAINER,
    RemoveCacheOnDrop = false,
    TorrentDisconnectTimeout = cfg.torrentLifetimeSeconds.coerceIn(
        TorrServerConfig.MIN_TORRENT_LIFETIME_SECONDS,
        TorrServerConfig.MAX_TORRENT_LIFETIME_SECONDS,
    ),
    DisableUpload = !cfg.seedingEnabled,
    ResponsiveMode = true,
    TrackTimecode = true,
    PreloadCache = 50,
    ReaderReadAHead = 95,
)

/**
 * Whether the change needs a container recreation. Image, port and folders end up
 * in `docker run` and mounts, so they cannot be applied live; cache, lifetime and
 * seeding go through `POST /settings`.
 */
fun torrServerRequiresContainerRecreate(before: TorrServerConfig, after: TorrServerConfig): Boolean = after.image != before.image ||
    after.port != before.port ||
    after.cachePath != before.cachePath ||
    after.configPath != before.configPath ||
    after.manageContainer != before.manageContainer
