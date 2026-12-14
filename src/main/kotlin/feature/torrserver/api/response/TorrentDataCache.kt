package com.github.korurg.feature.torrserver.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Shape of the `data` field TorrServer keeps for a library torrent.
 *
 * The server stores the file list here when it saves a torrent to its database
 * (`AddTorrentDB` in `server/torr/dbwrapper.go`), so an unloaded torrent still
 * knows its files. The outer key is the server product name.
 *
 * @see TorrentStatus.cachedFiles
 */
@Serializable
internal data class TorrentDataCache(
    @SerialName("TorrServer") val torrServer: TorrentDataFiles = TorrentDataFiles(),
)
