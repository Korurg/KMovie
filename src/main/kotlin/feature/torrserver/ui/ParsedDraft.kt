package com.github.korurg.feature.torrserver.ui

import com.github.korurg.configuration.model.TorrServerConfig

/** Parsed draft: per-field validity flags plus the assembled config. */
internal data class ParsedDraft(
    val imageValid: Boolean,
    val portValid: Boolean,
    val perTorrentValid: Boolean,
    val globalValid: Boolean,
    val lifetimeValid: Boolean,
    val deleteOlderThanValid: Boolean,
    val cachePathValid: Boolean,
    val configPathValid: Boolean,
    val config: TorrServerConfig,
) {
    val allValid: Boolean
        get() = imageValid &&
            portValid &&
            perTorrentValid &&
            globalValid &&
            lifetimeValid &&
            deleteOlderThanValid &&
            cachePathValid &&
            configPathValid

    companion object {
        fun of(draft: Draft, fallback: TorrServerConfig): ParsedDraft {
            val perTorrent = draft.cachePerTorrent.toGibBytes()
            val global = draft.cacheGlobal.toGibBytes()
            val port = draft.port.toIntOrNull()?.takeIf { it in 1..65535 }
            val lifetime = draft.lifetime.toIntOrNull()?.takeIf {
                it in TorrServerConfig.MIN_TORRENT_LIFETIME_SECONDS..TorrServerConfig.MAX_TORRENT_LIFETIME_SECONDS
            }
            val deleteOlderThan = draft.deleteOlderThanDays.toIntOrNull()?.takeIf {
                it in TorrServerConfig.MIN_DELETE_OLDER_THAN_DAYS..TorrServerConfig.MAX_DELETE_OLDER_THAN_DAYS
            }
            val cachePath = draft.cachePath.trim().takeIf(::isUsablePath)
            val configPath = draft.configPath.trim().takeIf(::isUsablePath)
            val image = draft.image.trim().takeIf { it.contains(':') || it.contains('/') }
            return ParsedDraft(
                imageValid = image != null,
                portValid = port != null,
                perTorrentValid = perTorrent != null,
                globalValid = global != null,
                lifetimeValid = lifetime != null,
                deleteOlderThanValid = deleteOlderThan != null,
                cachePathValid = cachePath != null,
                configPathValid = configPath != null,
                config = fallback.copy(
                    manageContainer = draft.manageContainer,
                    image = image ?: draft.image,
                    port = port ?: fallback.port,
                    cachePerTorrentBytes = perTorrent ?: fallback.cachePerTorrentBytes,
                    cacheGlobalBytes = global ?: fallback.cacheGlobalBytes,
                    torrentLifetimeSeconds = lifetime ?: fallback.torrentLifetimeSeconds,
                    deleteOlderThanDays = deleteOlderThan ?: fallback.deleteOlderThanDays,
                    seedingEnabled = draft.seeding,
                    cachePath = cachePath ?: draft.cachePath,
                    configPath = configPath ?: draft.configPath,
                ),
            )
        }

        /** Docker mounts accept only an absolute path or one starting with `~/`. */
        private fun isUsablePath(path: String): Boolean =
            path.startsWith("/") || path.startsWith("~/") || (path.length > 2 && path[1] == ':')
    }
}
