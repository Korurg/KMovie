package com.github.korurg.feature.home

import com.github.korurg.database.entity.JackettRelease
import com.github.korurg.database.entity.TmdbTitle
import com.github.korurg.database.entity.WatchProgress
import com.github.korurg.feature.home.domain.ContinueWatchingItem
import com.github.korurg.shared.language.Language

/**
 * Maps database entities of the "continue watching" join to its card model.
 *
 * The fallback chain is the point: a TMDB title supplies the localized name and the
 * poster, a Jackett release supplies the title and the quality badge, and the file
 * name is the last resort. A missing row never drops the resume point.
 */
internal object ContinueWatchingMapper {

    fun WatchProgress.toItem(
        release: JackettRelease?,
        title: TmdbTitle?,
        titleText: String?,
        language: Language,
    ): ContinueWatchingItem {
        val fileTitle = filePath.substringAfterLast('/').substringBeforeLast('.')
        return ContinueWatchingItem(
            torrentHash = torrentHash,
            filePath = filePath,
            fileIndex = fileIndex,
            positionSeconds = positionSeconds,
            durationSeconds = durationSeconds,
            finished = finished,
            title = titleText ?: release?.title ?: fileTitle,
            tracker = release?.tracker,
            quality = release?.quality?.label,
            tmdbTitle = titleText,
            tmdbPosterPath = title?.posterPath,
            lastWatchedAt = lastWatchedAt,
        )
    }
}
