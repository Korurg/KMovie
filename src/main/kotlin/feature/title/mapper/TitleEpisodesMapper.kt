package com.github.korurg.feature.title.mapper

import com.github.korurg.feature.episodes.domain.EpisodeProgress
import com.github.korurg.feature.episodes.domain.EpisodeRow
import com.github.korurg.feature.episodes.domain.SeasonRow
import com.github.korurg.feature.episodes.domain.TitleEpisodes
import com.github.korurg.feature.title.domain.TitleEpisodeProgress
import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleEpisodesModel
import com.github.korurg.feature.title.domain.TitleSeasonRow

/** Maps the series block built by the episodes feature to the title card UI model. */
fun TitleEpisodes.toModel(): TitleEpisodesModel = TitleEpisodesModel(
    seasons = seasons.map { it.toModel() },
    continueWatching = continueWatching?.toModel(),
    upNext = upNext?.toModel(),
)

private fun SeasonRow.toModel(): TitleSeasonRow = TitleSeasonRow(
    season = season,
    name = name,
    airYear = airYear,
    episodes = episodes.map { it.toModel() },
    knownEpisodes = knownEpisodes,
    availableEpisodes = availableEpisodes,
)

private fun EpisodeRow.toModel(): TitleEpisodeRow = TitleEpisodeRow(
    ref = ref,
    name = name,
    airDate = airDate,
    runtimeMinutes = runtimeMinutes,
    stillPath = stillPath,
    filePath = filePath,
    fileName = fileName,
    fileIndex = fileIndex,
    torrentHash = torrentHash,
    progress = progress?.toModel(),
)

private fun EpisodeProgress.toModel(): TitleEpisodeProgress = TitleEpisodeProgress(
    positionSeconds = positionSeconds,
    durationSeconds = durationSeconds,
    watchedToEnd = watchedToEnd,
    lastWatchedAt = lastWatchedAt,
)
