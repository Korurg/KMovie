package com.github.korurg.feature.torrserver.parser

import com.github.korurg.feature.torrserver.api.response.TorrentDataCache
import com.github.korurg.shared.serialization.AppJson
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging

private val logger = KotlinLogging.logger {}

/** Decodes the persisted file list of an unloaded library torrent. */
internal fun decodeTorrentCachedFiles(data: String): List<TorrentFile> {
    if (data.isBlank()) return emptyList()
    return runCatching {
        AppJson.cache.decodeFromString<TorrentDataCache>(data).torrServer.files
    }.onFailure { logger.error(it) { "torrserver: cannot parse the cached file list" } }
        .getOrDefault(emptyList())
}
