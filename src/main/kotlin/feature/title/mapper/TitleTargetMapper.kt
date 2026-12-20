package com.github.korurg.feature.title.mapper

import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.title.domain.TitleOpenTarget

/** Maps the title card entry point to the episodes feature target. */
fun TitleOpenTarget.toEpisodeTarget(): TitleTarget = when (this) {
    is TitleOpenTarget.Tmdb -> TitleTarget.Tmdb(
        id = id,
        type = type,
        title = title,
        originalTitle = originalTitle,
        releaseYear = releaseYear,
    )

    is TitleOpenTarget.Release -> TitleTarget.Release(
        name = name,
        originalName = originalName,
        year = year,
        type = type,
    )

    is TitleOpenTarget.Resume -> TitleTarget.Resume(
        torrentHash = torrentHash,
        filePath = filePath,
        fileName = fileName,
        name = name,
        year = year,
        type = type,
        season = season,
        episode = episode,
    )
}

/** Maps an episodes target back to the title card entry point. */
fun TitleTarget.toOpenTarget(): TitleOpenTarget = when (this) {
    is TitleTarget.Tmdb -> TitleOpenTarget.Tmdb(
        id = id,
        type = type,
        title = title,
        originalTitle = originalTitle,
        releaseYear = releaseYear,
    )

    is TitleTarget.Release -> TitleOpenTarget.Release(
        name = name,
        originalName = originalName,
        year = year,
        type = type,
    )

    is TitleTarget.Resume -> TitleOpenTarget.Resume(
        torrentHash = torrentHash,
        filePath = filePath,
        fileName = fileName,
        name = name,
        year = year,
        type = type,
        season = season,
        episode = episode,
    )
}
