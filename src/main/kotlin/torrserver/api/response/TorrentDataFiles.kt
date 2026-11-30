package com.github.korurg.torrserver.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Files nested under `TorrServer` in [TorrentDataCache]. */
@Serializable
internal data class TorrentDataFiles(
    @SerialName("Files") val files: List<TorrentFile> = emptyList(),
)
