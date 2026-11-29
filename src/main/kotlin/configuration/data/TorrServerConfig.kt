package com.github.korurg.configuration.data

import kotlinx.serialization.Serializable

/**
 * TorrServer and its Docker container settings.
 *
 * All sizes are stored in bytes and all durations in seconds; the settings screen
 * converts them to GiB, seconds and days for display.
 *
 * Defaults follow what was verified in docs/torrserver.md: 20 GiB cache per
 * torrent, 30 s in-memory lifetime, disk cache under `~/.kmovie/torrserver/cache`,
 * config under `~/.kmovie/torrserver/config`, seeding enabled.
 */
@Serializable
data class TorrServerConfig(
    val image: String = DEFAULT_IMAGE,
    val port: Int = DEFAULT_PORT,
    /** Bytes. TorrServer applies this limit to every torrent separately. */
    val cachePerTorrentBytes: Long = DEFAULT_CACHE_PER_TORRENT_BYTES,
    /** Bytes. Stored but not applied: TorrServer has no global cache limit. */
    val cacheGlobalBytes: Long = DEFAULT_CACHE_GLOBAL_BYTES,
    /** Seconds without readers before the server unloads a torrent from memory (server caps at 60). */
    val torrentLifetimeSeconds: Int = DEFAULT_TORRENT_LIFETIME_SECONDS,
    /**
     * Days. Library torrents older than this are deleted together with their disk
     * cache. `0` disables the cleanup. This only removes entries; it does not keep
     * torrents loaded, because TorrServer unloads them 60 s after the last reader.
     */
    val deleteOlderThanDays: Int = DEFAULT_DELETE_OLDER_THAN_DAYS,
    val seedingEnabled: Boolean = true,
    val cachePath: String = DEFAULT_CACHE_PATH,
    val configPath: String = DEFAULT_CONFIG_PATH,
    /** Start and stop the container together with the application. */
    val manageContainer: Boolean = true,
) {
    /** Cleanup threshold in seconds; `0` means disabled. */
    val deleteOlderThanSeconds: Long
        get() = deleteOlderThanDays.coerceAtLeast(0) * 24L * 60 * 60

    companion object {
        const val DEFAULT_IMAGE = "ghcr.io/yourok/torrserver:latest"
        const val DEFAULT_PORT = 8090
        const val DEFAULT_CACHE_PER_TORRENT_BYTES = 20L * 1024 * 1024 * 1024
        const val DEFAULT_CACHE_GLOBAL_BYTES = 100L * 1024 * 1024 * 1024

        /** The server clamps the value to 60 s, so offering more would be a lie. */
        const val DEFAULT_TORRENT_LIFETIME_SECONDS = 30
        const val MIN_TORRENT_LIFETIME_SECONDS = 5
        const val MAX_TORRENT_LIFETIME_SECONDS = 60

        const val DEFAULT_DELETE_OLDER_THAN_DAYS = 7
        const val MIN_DELETE_OLDER_THAN_DAYS = 0
        const val MAX_DELETE_OLDER_THAN_DAYS = 365

        const val DEFAULT_CACHE_PATH = "~/.kmovie/torrserver/cache"
        const val DEFAULT_CONFIG_PATH = "~/.kmovie/torrserver/config"

        const val CONTAINER_NAME = "kmovie-torrserver"
        const val MANAGED_LABEL = "kmovie.managed"
        const val MANAGED_LABEL_VALUE = "torrserver"
    }
}
