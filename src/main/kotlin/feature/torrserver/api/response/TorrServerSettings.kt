package com.github.korurg.feature.torrserver.api.response

import com.github.korurg.shared.serialization.AppJson
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Subset of `BTSets` that kmovie actually manages. Unset fields are `null` on
 * purpose: the server replaces the whole settings object on save, so the client
 * patches only these keys over the current server response (раздел
 * «`POST /settings` — это полная замена, не merge» в docs/torrserver.md).
 */
@Serializable
internal data class TorrServerSettings(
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
    /** Encodes the managed fields with their `@SerialName` keys, omitting unset ones. */
    fun asJsonFields(): Map<String, JsonPrimitive> = AppJson.network.encodeToJsonElement(serializer(), this).jsonObject
        .mapValues { it.value.jsonPrimitive }

    /**
     * Compares only the fields [other] manages. `this` is the server response,
     * `other` is what kmovie wants, so unset fields of `other` are ignored.
     */
    fun differsFrom(other: TorrServerSettings): Boolean {
        val mine = asJsonFields()
        return other.asJsonFields().any { (key, wanted) -> mine[key] != wanted }
    }
}
