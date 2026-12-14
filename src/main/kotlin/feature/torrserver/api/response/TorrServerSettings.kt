package com.github.korurg.feature.torrserver.api.response

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

/**
 * Subset of `BTSets` that kmovie actually manages. Unset fields are `null` on
 * purpose: the server replaces the whole settings object on save, so the client
 * patches only these keys over the current server response (раздел «`POST /settings` — это полная замена, не merge» в docs/torrserver.md).
 */
@Serializable
data class TorrServerSettings(
    val CacheSize: Long? = null,
    val PreloadCache: Int? = null,
    val ReaderReadAHead: Int? = null,
    val UseDisk: Boolean? = null,
    val TorrentsSavePath: String? = null,
    val RemoveCacheOnDrop: Boolean? = null,
    val TorrentDisconnectTimeout: Int? = null,
    val DisableUpload: Boolean? = null,
    val ResponsiveMode: Boolean? = null,
    val TrackTimecode: Boolean? = null,
) {
    /** Enumerates the non-null fields as JSON-ready key/value pairs. */
    fun asJsonFields(): Map<String, JsonPrimitive> = buildMap {
        CacheSize?.let { put("CacheSize", JsonPrimitive(it)) }
        PreloadCache?.let { put("PreloadCache", JsonPrimitive(it)) }
        ReaderReadAHead?.let { put("ReaderReadAHead", JsonPrimitive(it)) }
        UseDisk?.let { put("UseDisk", JsonPrimitive(it)) }
        TorrentsSavePath?.let { put("TorrentsSavePath", JsonPrimitive(it)) }
        RemoveCacheOnDrop?.let { put("RemoveCacheOnDrop", JsonPrimitive(it)) }
        TorrentDisconnectTimeout?.let { put("TorrentDisconnectTimeout", JsonPrimitive(it)) }
        DisableUpload?.let { put("DisableUpload", JsonPrimitive(it)) }
        ResponsiveMode?.let { put("ResponsiveMode", JsonPrimitive(it)) }
        TrackTimecode?.let { put("TrackTimecode", JsonPrimitive(it)) }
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
