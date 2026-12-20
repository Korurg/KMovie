package com.github.korurg.feature.episodes.domain

import com.github.korurg.feature.tmdb.domain.TmdbSeason
import com.github.korurg.shared.torrent.TorrentFile

/** Everything the series block builder reads for one title in one language. */
internal data class SeriesBlockData(
    val rows: List<EpisodeSource>,
    val catalog: List<TmdbSeason>,
    val mappings: Map<String, List<FileMapping>>,
    val filesByHash: Map<String, List<TorrentFile>>,
    val progressByEpisode: Map<Long, List<WatchProgress>>,
    val texts: Map<Long, EpisodeText>,
) {
    /** Stored episode row as the block needs it. */
    data class EpisodeSource(val id: Long, val seasonNumber: Int, val episodeNumber: Int?, val episodeEndNumber: Int?)

    /** One torrent file mapped to an episode. */
    data class FileMapping(val episodeId: Long, val torrentHash: String, val filePath: String)

    /** Stored watch progress of one file. */
    data class WatchProgress(
        val positionSeconds: Int,
        val durationSeconds: Int,
        val finished: Boolean,
        val lastWatchedAt: Long,
        val watchCount: Int,
        val torrentHash: String,
        val filePath: String,
    )

    /** Stored localized text of one episode. */
    data class EpisodeText(val name: String?, val airDate: String?, val runtimeMinutes: Int?, val stillPath: String?)
}
