package com.github.korurg.feature.search

import com.github.korurg.feature.search.domain.SearchAudioPort
import com.github.korurg.feature.search.domain.SearchLibraryPort
import com.github.korurg.feature.search.domain.SearchWatchPort
import com.github.korurg.shared.ranking.ReleaseRankingPort

/** Ports connecting search to ranking, watching and audio features. */
class SearchPortsService(
    /** Release ranking. */
    val ranking: ReleaseRankingPort,
    /** Watch pipeline. */
    val watchPort: SearchWatchPort,
    /** Dubbing options and ratings. */
    val audioPort: SearchAudioPort,
    /** Library add progress. */
    val libraryPort: SearchLibraryPort,
)
