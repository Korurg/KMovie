package com.github.korurg.feature.torrserver.domain

/** Settings kmovie applies to the server. */
fun desiredServerSettings(settings: TorrServerSettingsData): TorrServerServerSettings = TorrServerServerSettings(
    cacheSize = settings.cachePerTorrentBytes,
    useDisk = true,
    torrentsSavePath = TorrServerServicePaths.CACHE_IN_CONTAINER,
    removeCacheOnDrop = false,
    torrentDisconnectTimeout = settings.torrentLifetimeSeconds.coerceIn(
        TorrServerSettingsData.MIN_TORRENT_LIFETIME_SECONDS,
        TorrServerSettingsData.MAX_TORRENT_LIFETIME_SECONDS,
    ),
    disableUpload = !settings.seedingEnabled,
    responsiveMode = true,
    trackTimecode = true,
    preloadCache = 50,
    readerReadAHead = 95,
)

/**
 * Whether the change needs a container recreation. Image, port and folders end up
 * in `docker run` and mounts, so they cannot be applied live; cache, lifetime and
 * seeding go through `POST /settings`.
 */
fun torrServerRequiresContainerRecreate(before: TorrServerSettingsData, after: TorrServerSettingsData): Boolean =
    after.image != before.image ||
        after.port != before.port ||
        after.cachePath != before.cachePath ||
        after.configPath != before.configPath ||
        after.manageContainer != before.manageContainer
