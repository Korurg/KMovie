package com.github.korurg.feature.home.mapper

import com.github.korurg.database.domain.application.ReleaseRecord
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.feature.home.domain.ContinueWatchingItem
import com.github.korurg.feature.jackett.domain.ReleaseTitleParser
import com.github.korurg.shared.episode.EpisodeNameParser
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

    /**
     * Key that collapses copies of one film.
     *
     * The stored title is the strongest identity: two releases of "Дюна: Часть вторая"
     * are the same card even when their names differ. Without one, the name parsed out of
     * the release is the fallback, compared letter-and-digit only so punctuation and case
     * do not split the very same film.
     */
    fun ContinueWatchingItem.cardIdentity(
        titlesByReleaseId: Map<Long, TitleRecord>,
        releaseIdsByHash: Map<String, List<Long>>,
    ): String {
        val titleId = releaseIdsByHash[torrentHash.lowercase()].orEmpty()
            .firstNotNullOfOrNull { titlesByReleaseId[it]?.id }
        if (titleId != null) return "title:$titleId"
        return "name:" + ReleaseTitleParser.parse(title)
            .name
            .orEmpty()
            .filter { it.isLetterOrDigit() }
            .lowercase()
    }
}
