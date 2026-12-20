package com.github.korurg.feature.torrents.mapper

import com.github.korurg.feature.torrents.domain.TorrentStorage
import com.github.korurg.feature.torrserver.domain.StorageInfo

/** Maps TorrServer disk usage to the torrents screen's own model. */
fun StorageInfo.toTorrentStorage(): TorrentStorage = TorrentStorage(
    cacheBytes = cacheBytes,
    cacheFiles = cacheFiles,
    freeBytes = freeBytes,
)
