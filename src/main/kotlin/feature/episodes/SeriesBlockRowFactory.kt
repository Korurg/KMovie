package com.github.korurg.feature.episodes

import com.github.korurg.database.domain.EpisodeTextRecord
import com.github.korurg.feature.episodes.domain.EpisodeRef
import com.github.korurg.feature.episodes.domain.EpisodeRow

internal fun catalogEpisodeRow(
    season: Int,
    number: Int,
    textByRef: Map<Pair<Int, Int?>, EpisodeTextRecord>,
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
