package com.github.korurg.feature.torrserver.domain

/**
 * Settings kmovie applies to the TorrServer server over REST.
 *
 * Unset fields are `null` on purpose: the server replaces the whole settings object
 * on save, so only managed keys are patched over the current server response.
 */
data class TorrServerServerSettings(
    /** Cache size. */
    val cacheSize: Long? = null,
    /** Preload cache. */
    val preloadCache: Int? = null,
    /** Reader read a head. */
    val readerReadAHead: Int? = null,
    /** Whether use disk. */
    val useDisk: Boolean? = null,
    /** Torrents save path. */
    val torrentsSavePath: String? = null,
    /** Whether remove cache on drop. */
    val removeCacheOnDrop: Boolean? = null,
    /** Torrent disconnect timeout. */
    val torrentDisconnectTimeout: Int? = null,
    /** Whether disable upload. */
    val disableUpload: Boolean? = null,
    /** Whether responsive mode. */
    val responsiveMode: Boolean? = null,
    /** Whether track timecode. */
    val trackTimecode: Boolean? = null,
)
