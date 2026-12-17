package com.github.korurg.feature.episodes

import com.github.korurg.database.domain.EpisodeFileRecord
import com.github.korurg.database.domain.EpisodeRecord
import com.github.korurg.database.domain.EpisodeTextRecord
import com.github.korurg.database.domain.WatchProgressRecord
import com.github.korurg.feature.tmdb.domain.TmdbSeason
import com.github.korurg.shared.torrent.TorrentFile

/** Everything the series block builder reads for one title in one language. */
internal data class SeriesBlockData(
    val rows: List<EpisodeRecord>,
    val catalog: List<TmdbSeason>,
    val mappings: Map<String, List<EpisodeFileRecord>>,
    val filesByHash: Map<String, List<TorrentFile>>,
    val progressByEpisode: Map<Long, List<WatchProgressRecord>>,
    val texts: Map<Long, EpisodeTextRecord>,
)
