package com.github.korurg.feature.collection.mapper

import com.github.korurg.database.domain.application.TitleEpisodeRecord
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.TitleStatusRecord
import com.github.korurg.database.domain.application.TitleTmdbInfoRecord
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.feature.collection.catalog.CollectionSnapshot
import com.github.korurg.feature.collection.domain.CollectionItem
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType

/** Builds collection items from one database snapshot. */
internal fun collectionItems(snapshot: CollectionSnapshot, language: Language): List<CollectionItem> =
    snapshot.titleRecords.map { (titleId, title) ->
        buildItem(
            title = title,
            record = snapshot.statuses[titleId],
            rows = snapshot.history[titleId].orEmpty(),
            episodes = snapshot.episodesByTitle[titleId].orEmpty(),
            tmdbInfo = snapshot.tmdbByTitle[titleId],
        ).copy(name = collectionTitleName(snapshot.translations, titleId, language))
    }

private fun buildItem(
    title: TitleRecord,
    record: TitleStatusRecord?,
    rows: List<WatchProgressRecord>,
    episodes: List<TitleEpisodeRecord>,
    tmdbInfo: TitleTmdbInfoRecord?,
): CollectionItem {
    val latest = rows.maxByOrNull { it.lastWatchedAt }
    val latestEpisode = latest?.episodeId?.let { id -> episodes.firstOrNull { it.id == id } }
    val isSeries = title.mediaType == MediaType.TV
    val watched = rows.asSequence().filter { it.finished }.mapNotNull { it.episodeId }.toSet()
    val numberedEpisodes = episodes.filter { it.episodeNumber != null }
    return CollectionItem(
        titleId = title.id,
        name = "",
        mediaType = title.mediaType,
        tmdbId = tmdbInfo?.tmdbId,
        releaseYear = title.releaseYear,
        posterPath = title.posterPath,
        status = record?.status,
        favorite = record?.favorite == true,
        watchedEpisodes = if (isSeries) numberedEpisodes.count { it.id in watched } else 0,
        totalEpisodes = if (isSeries) {
            tmdbInfo?.numberOfEpisodes?.takeIf { it > 0 } ?: numberedEpisodes.size
        } else {
            0
        },
        lastSeasonNumber = latestEpisode?.seasonNumber,
        lastEpisodeNumber = latestEpisode?.episodeNumber,
        positionSeconds = latest?.positionSeconds ?: 0,
        durationSeconds = latest?.durationSeconds ?: 0,
        watchCount = rows.sumOf { it.watchCount },
        lastActivityAt = latest?.lastWatchedAt ?: record?.updatedAt ?: 0,
        resumeTorrentHash = latest?.torrentHash,
        resumeFilePath = latest?.filePath,
        resumeFileIndex = latest?.fileIndex ?: 0,
        resumeFinished = latest?.finished == true,
    )
}
