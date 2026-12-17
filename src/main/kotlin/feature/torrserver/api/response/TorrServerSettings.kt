package com.github.korurg.feature.torrserver.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

/**
 * Subset of `BTSets` that kmovie actually manages. Unset fields are `null` on
 * purpose: the server replaces the whole settings object on save, so the client
 * patches only these keys over the current server response (раздел
 * «`POST /settings` — это полная замена, не merge» в docs/torrserver.md).
 */
@Serializable
data class TorrServerSettings(
    /** Cache size. */
    @SerialName("CacheSize")
    val cacheSize: Long? = null,
    /** Preload cache. */
    @SerialName("PreloadCache")
    val preloadCache: Int? = null,
    /** Reader read a head. */
    @SerialName("ReaderReadAHead")
    val readerReadAHead: Int? = null,
    /** Whether use disk. */
    @SerialName("UseDisk")
    val useDisk: Boolean? = null,
    /** Torrents save path. */
    @SerialName("TorrentsSavePath")
    val torrentsSavePath: String? = null,
    /** Whether remove cache on drop. */
    @SerialName("RemoveCacheOnDrop")
    val removeCacheOnDrop: Boolean? = null,
    /** Torrent disconnect timeout. */
    @SerialName("TorrentDisconnectTimeout")
    val torrentDisconnectTimeout: Int? = null,
    /** Whether disable upload. */
    @SerialName("DisableUpload")
    val disableUpload: Boolean? = null,
    /** Whether responsive mode. */
    @SerialName("ResponsiveMode")
    val responsiveMode: Boolean? = null,
    /** Whether track timecode. */
    @SerialName("TrackTimecode")
    val trackTimecode: Boolean? = null,
) {
    /** Enumerates the non-null fields as JSON-ready key/value pairs. */
    fun asJsonFields(): Map<String, JsonPrimitive> = buildMap {
        cacheSize?.let { put("CacheSize", JsonPrimitive(it)) }
        preloadCache?.let { put("PreloadCache", JsonPrimitive(it)) }
        readerReadAHead?.let { put("ReaderReadAHead", JsonPrimitive(it)) }
        useDisk?.let { put("UseDisk", JsonPrimitive(it)) }
        torrentsSavePath?.let { put("TorrentsSavePath", JsonPrimitive(it)) }
        removeCacheOnDrop?.let { put("RemoveCacheOnDrop", JsonPrimitive(it)) }
        torrentDisconnectTimeout?.let { put("TorrentDisconnectTimeout", JsonPrimitive(it)) }
        disableUpload?.let { put("DisableUpload", JsonPrimitive(it)) }
        responsiveMode?.let { put("ResponsiveMode", JsonPrimitive(it)) }
        trackTimecode?.let { put("TrackTimecode", JsonPrimitive(it)) }
    }

    /**
     * Compares only the fields [other] manages. `this` is the server response,
     * `other` is what kmovie wants, so unset fields of `other` are ignored.
     */
    fun differsFrom(other: TorrServerSettings): Boolean {
        val mine = asJsonFields()
        return other.asJsonFields().any { (key, wanted) -> mine[key] != wanted }
    }
}
