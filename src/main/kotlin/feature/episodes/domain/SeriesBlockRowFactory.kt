package com.github.korurg.feature.episodes.domain

import com.github.korurg.shared.episode.EpisodeRef

/** A catalog episode that no stored row or file describes yet. */
internal fun catalogEpisodeRow(
    season: Int,
    number: Int,
    textByRef: Map<Pair<Int, Int?>, SeriesBlockData.EpisodeText>,
): EpisodeRow {
    val text = textByRef[season to number]
    return EpisodeRow(
        ref = EpisodeRef(season, number),
        name = text?.name,
        airDate = text?.airDate,
        runtimeMinutes = text?.runtimeMinutes,
        stillPath = text?.stillPath,
        filePath = null,
        fileIndex = 0,
        torrentHash = null,
        progress = null,
    )
}
