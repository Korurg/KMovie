package com.github.korurg.torrserver.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Shape of the `data` field TorrServer keeps for a library torrent.
 *
 * The server stores the file list here when it saves a torrent to its database
 * (`AddTorrentDB` in `server/torr/dbwrapper.go`), so an unloaded torrent still
 * knows its files. The outer key is the server product name.
 */
@Serializable
internal data class TorrentDataCache(
    @SerialName("TorrServer") val torrServer: TorrentDataFiles = TorrentDataFiles(),
)

@Serializable
internal data class TorrentDataFiles(
    @SerialName("Files") val files: List<TorrentFile> = emptyList(),
)

internal val cacheJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}
