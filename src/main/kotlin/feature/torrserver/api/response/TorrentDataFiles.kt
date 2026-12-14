package com.github.korurg.feature.torrserver.api.response

import com.github.korurg.shared.torrent.TorrentFile
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Files nested under `TorrServer` in [TorrentDataCache]. */
@Serializable
internal data class TorrentDataFiles(
    @SerialName("Files") val files: List<TorrentFile> = emptyList(),
)
