package com.github.korurg.feature.collection

import com.github.korurg.database.CollectionRepository
import com.github.korurg.database.TitleLinksRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.domain.application.TitleEpisodeRecord
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.TitleStatusRecord
import com.github.korurg.database.domain.application.TitleTmdbInfoRecord
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.feature.collection.domain.CollectionItem
import com.github.korurg.feature.collection.mapper.collectionTitleName
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Builds collection items of stored titles with localized metadata and latest progress. */
internal class CollectionItemService(
    private val titles: TitleRepository,
    private val links: TitleLinksRepository,
    private val collection: CollectionRepository,
    language: () -> Language,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val languageProvider: () -> Language = language

    /** One item per stored title, combining statuses, history, episodes and TMDB facts. */
    suspend fun load(
        history: Map<Long, List<WatchProgressRecord>>,
        statuses: Map<Long, TitleStatusRecord>,
    ): List<CollectionItem> = withContext(ioDispatcher) {
        val titleRecords = titles.titlesByIds(statuses.keys + history.keys)
        val episodesByTitle = collection.episodesByTitleIds(titleRecords.keys)
        val tmdbByTitle = collection.tmdbInfoByTitleIds(titleRecords.keys)
        val translations = links.translations(titleRecords.keys)
        val language = languageProvider()
        titleRecords.map { (titleId, title) ->
            buildItem(
                title = title,
                record = statuses[titleId],
                rows = history[titleId].orEmpty(),
                episodes = episodesByTitle[titleId].orEmpty(),
                tmdbInfo = tmdbByTitle[titleId],
            ).copy(name = collectionTitleName(translations, titleId, language))
        }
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
}
