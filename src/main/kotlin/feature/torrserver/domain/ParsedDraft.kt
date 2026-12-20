package com.github.korurg.feature.torrserver.domain

/** Parsed draft: per-field validity flags plus the assembled settings. */
data class ParsedDraft(
    /** Image valid. */
    val imageValid: Boolean,
    /** Port valid. */
    val portValid: Boolean,
    /** Per torrent valid. */
    val perTorrentValid: Boolean,
    /** Global valid. */
    val globalValid: Boolean,
    /** Lifetime valid. */
    val lifetimeValid: Boolean,
    /** Delete older than valid. */
    val deleteOlderThanValid: Boolean,
    /** Cache path valid. */
    val cachePathValid: Boolean,
    /** Config path valid. */
    val configPathValid: Boolean,
    /** Config. */
    val config: TorrServerSettingsData,
) {
    /** Whether every field is valid. */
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
        fun of(draft: Draft, fallback: TorrServerSettingsData): ParsedDraft {
            val perTorrent = draft.cachePerTorrent.toGibBytes()
            val global = draft.cacheGlobal.toGibBytes()
            val port = draft.port.toIntOrNull()?.takeIf { it in 1..65535 }
            val minLifetime = TorrServerSettingsData.MIN_TORRENT_LIFETIME_SECONDS
            val maxLifetime = TorrServerSettingsData.MAX_TORRENT_LIFETIME_SECONDS
            val lifetime = draft.lifetime.toIntOrNull()?.takeIf { it in minLifetime..maxLifetime }
            val minDeleteDays = TorrServerSettingsData.MIN_DELETE_OLDER_THAN_DAYS
            val maxDeleteDays = TorrServerSettingsData.MAX_DELETE_OLDER_THAN_DAYS
            val deleteOlderThan = draft.deleteOlderThanDays.toIntOrNull()?.takeIf { it in minDeleteDays..maxDeleteDays }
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
