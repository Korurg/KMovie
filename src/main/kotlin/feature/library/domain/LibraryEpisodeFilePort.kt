package com.github.korurg.feature.library.domain

import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.torrent.TorrentFile

/** Picks the file to watch from the episode catalog of a title. */
interface LibraryEpisodeFilePort {
    /** The file a series starts with, or `null` when the parser cannot tell. */
    suspend fun startFile(
        titleId: Long,
        torrentHash: String,
        files: List<TorrentFile>,
        continued: EpisodeRef?,
    ): TorrentFile?

    /** The file of exactly [episode], or `null` when the torrent does not hold it. */
    suspend fun startEpisodeFile(
        titleId: Long,
        torrentHash: String,
        files: List<TorrentFile>,
        episode: EpisodeRef,
    ): TorrentFile?
}
