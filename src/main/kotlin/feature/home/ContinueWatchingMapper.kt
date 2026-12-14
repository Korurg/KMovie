package com.github.korurg.feature.home

import com.github.korurg.database.domain.ReleaseRecord
import com.github.korurg.database.domain.TitleRecord
import com.github.korurg.database.domain.WatchProgressRecord
import com.github.korurg.feature.episodes.EpisodeNameParser
import com.github.korurg.feature.home.domain.ContinueWatchingItem
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType

/**
 * Maps database entities of the "continue watching" join to its card model.
 *
 * The fallback chain is the point: a TMDB title supplies the localized name and the
 * poster, a Jackett release supplies the title and the quality badge, and the file
 * name is the last resort. A missing row never drops the resume point.
 */
internal object ContinueWatchingMapper {

    /** A file name with a season and episode belongs to a series, not a film. */
    private fun String.looksLikeEpisode(): Boolean = EpisodeNameParser.parse(this).episode != null

    fun WatchProgressRecord.toItem(
        release: ReleaseRecord?,
        title: TitleRecord?,
        titleText: String?,
        language: Language,
    ): ContinueWatchingItem {
        val fileTitle = filePath.substringAfterLast('/').substringBeforeLast('.')
        val parsed = EpisodeNameParser.parse(filePath)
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
            mediaType = title?.mediaType ?: if (fileTitle.looksLikeEpisode()) {
                MediaType.TV
            } else {
                MediaType.MOVIE
            },
            season = parsed.season,
            episode = parsed.episode,
        )
    }
}
