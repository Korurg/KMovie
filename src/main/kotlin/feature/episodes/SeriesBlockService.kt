package com.github.korurg.feature.episodes

import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.episodes.domain.EpisodeProgress
import com.github.korurg.feature.episodes.domain.EpisodeRow
import com.github.korurg.feature.episodes.domain.SeasonRow
import com.github.korurg.feature.episodes.domain.SeriesBlockData
import com.github.korurg.feature.episodes.domain.TitleCard
import com.github.korurg.feature.episodes.domain.TitleEpisodes
import com.github.korurg.feature.episodes.domain.catalogEpisodeRow
import com.github.korurg.feature.tmdb.domain.TmdbSeason
import com.github.korurg.shared.episode.EpisodeNameParser
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * The series block of a title: seasons from the catalog merged with what the torrents
 * hold and what was watched.
 *
 * [catalog] is TMDB's season list; when it is empty the parsed files are the catalog.
 * [filesByHash] maps every torrent of the title to its video files, which is how a file
 * is found for an episode before anything was ever played.
 */
class SeriesBlockService(
    private val episodes: EpisodeRepository,
    private val progress: WatchProgressRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    suspend fun build(
        titleId: Long,
        catalog: List<TmdbSeason>,
        filesByHash: Map<String, List<TorrentFile>>,
        language: Language,
        resumeFile: TitleCard.ResumeFile? = null,
    ): TitleEpisodes = withContext(ioDispatcher) {
        val data = loadData(titleId, catalog, filesByHash, language)
        // The file the card was opened from: the episode it names is listed even when
        // no torrent holds it yet, so a season is never empty just because the release
        // was not downloaded.
        val resumeEpisode = resumeFile?.let { resumeRow(it, data.rows, data.progressByEpisode) }
        val withResume = addResumeSeason(buildFileSeasons(data), resumeEpisode, catalog)
        val merged = mergeCatalog(withResume, data)
        val ordered = merged.sortedBy { it.season }
        TitleEpisodes(
            seasons = ordered,
            continueWatching = continueRow(ordered),
            upNext = nextRow(ordered),
        )
    }

    private fun loadData(
        titleId: Long,
        catalog: List<TmdbSeason>,
        filesByHash: Map<String, List<TorrentFile>>,
        language: Language,
    ): SeriesBlockData {
        val rows = runCatching { episodes.episodesOf(titleId) }
            .onFailure { logger.error(it) { "database: cannot read episodes of title $titleId" } }
            .getOrDefault(emptyList())
            .map { row ->
                SeriesBlockData.EpisodeSource(
                    id = row.id,
                    seasonNumber = row.seasonNumber,
                    episodeNumber = row.episodeNumber,
                    episodeEndNumber = row.episodeEndNumber,
                )
            }
        val mappings = runCatching { episodes.fileMappings(filesByHash.keys) }
            .onFailure { logger.error(it) { "database: cannot read episode file mappings" } }
            .getOrDefault(emptyMap())
            .mapValues { (_, list) ->
                list.map { mapping ->
                    SeriesBlockData.FileMapping(
                        episodeId = mapping.episodeId,
                        torrentHash = mapping.torrentHash,
                        filePath = mapping.filePath,
                    )
                }
            }
        val progressByEpisode = runCatching {
            progress.byEpisodes(rows.map { it.id })
        }.onFailure { logger.error(it) { "database: cannot read watch progress of title $titleId" } }
            .getOrDefault(emptyMap())
            .mapValues { (_, list) ->
                list.map { record ->
                    SeriesBlockData.WatchProgress(
                        positionSeconds = record.positionSeconds,
                        durationSeconds = record.durationSeconds,
                        finished = record.finished,
                        lastWatchedAt = record.lastWatchedAt,
                        watchCount = record.watchCount,
                        torrentHash = record.torrentHash,
                        filePath = record.filePath,
                    )
                }
            }
        val texts = runCatching { episodes.texts(rows.map { it.id }, language) }
            .onFailure { logger.error(it) { "database: cannot read episode texts of title $titleId" } }
            .getOrDefault(emptyMap())
            .mapValues { (_, text) ->
                SeriesBlockData.EpisodeText(
                    name = text.name,
                    airDate = text.airDate,
                    runtimeMinutes = text.runtimeMinutes,
                    stillPath = text.stillPath,
                )
            }
        return SeriesBlockData(rows, catalog, mappings, filesByHash, progressByEpisode, texts)
    }

    private fun buildFileSeasons(data: SeriesBlockData): List<SeasonRow> {
        // File per episode: the largest video of the tournament wins, and a file that
        // was watched already is preferred over a file that was not.
        val fileByEpisode = bestFiles(data.mappings, data.filesByHash, data.progressByEpisode)
        return data.rows.groupBy { it.seasonNumber }.map { (season, seasonRows) ->
            val episodes = seasonRows.map { row ->
                val ref = EpisodeRef(row.seasonNumber, row.episodeNumber, row.episodeEndNumber)
                val file = fileByEpisode[row.id]
                val text = data.texts[row.id]
                EpisodeRow(
                    ref = ref,
                    name = text?.name,
                    airDate = text?.airDate,
                    runtimeMinutes = text?.runtimeMinutes,
                    stillPath = text?.stillPath,
                    filePath = file?.path,
                    fileIndex = file?.id ?: 0,
                    torrentHash = file?.let { hashByFilePath(it, data.mappings) },
                    progress = data.progressByEpisode[row.id]?.firstOrNull()?.toEpisodeProgress(),
                )
            }
            val catalogSeason = data.catalog.firstOrNull { it.seasonNumber == season }
            SeasonRow(
                season = season,
                name = catalogSeason?.name,
                airYear = catalogSeason?.airYear,
                episodes = episodes,
                knownEpisodes = catalogSeason?.episodeCount ?: episodes.count { it.ref.episode != null },
                availableEpisodes = episodes.count { it.available },
            )
        }
    }

    private fun addResumeSeason(
        seasons: List<SeasonRow>,
        resumeEpisode: EpisodeRow?,
        catalog: List<TmdbSeason>,
    ): List<SeasonRow> {
        if (resumeEpisode == null) return seasons
        val withResume = seasons.toMutableList()
        val seasonRows = withResume.firstOrNull { it.season == resumeEpisode.ref.season }
        val updated = if (seasonRows != null) {
            seasonRows.copy(
                episodes = (seasonRows.episodes + resumeEpisode)
                    .distinctBy { it.ref }
                    .sortedBy { it.ref.episode ?: 0 },
            )
        } else {
            val catalogSeason = catalog.firstOrNull { it.seasonNumber == resumeEpisode.ref.season }
            SeasonRow(
                season = resumeEpisode.ref.season,
                name = catalogSeason?.name,
                airYear = catalogSeason?.airYear,
                episodes = listOf(resumeEpisode),
                knownEpisodes = 1,
                availableEpisodes = 0,
            )
        }
        withResume.removeAll { it.season == resumeEpisode.ref.season }
        withResume += updated
        return withResume
    }

    private fun mergeCatalog(withResume: List<SeasonRow>, data: SeriesBlockData): List<SeasonRow> {
        // A catalog episode the mapping has not reached yet can still be described:
        // the name lives on its own row, and the block finds it by season and number.
        val textByRef = data.rows.mapNotNull { row ->
            data.texts[row.id]?.let { text -> (row.seasonNumber to row.episodeNumber) to text }
        }.toMap()
        val fileSeasons = withResume.associateBy { it.season }
        // A catalog season with no files is still a season: it says what is missing, and
        // every episode the catalog knows is listed without a play button.
        val catalogSeasons = data.catalog.filter { it.episodeCount > 0 }.map { season ->
            val files = fileSeasons[season.seasonNumber]
            val known = (1..season.episodeCount).map { number ->
                val ref = EpisodeRef(season.seasonNumber, number)
                files?.episodes?.firstOrNull { it.ref == ref }
                    ?: catalogEpisodeRow(season.seasonNumber, number, textByRef)
            }
            // Files the catalog did not name (a special, an extra, a split) are kept
            // after the numbered ones instead of being dropped. EpisodeRecord 0 is one of
            // them: TMDB numbers a season from 1, while the release carries its
            // opening special as `2-00`. A file whose number the catalog does name is
            // already in [known] and is not listed twice.
            val catalogNumbers = (1..season.episodeCount).toSet()
            val extras = files?.episodes.orEmpty().filter { row ->
                row.ref.episode == null || row.ref.episode !in catalogNumbers
            }
            val episodes = (known + extras).sortedBy { it.ref.episode ?: Int.MAX_VALUE }
            SeasonRow(
                season = season.seasonNumber,
                name = season.name,
                airYear = season.airYear,
                episodes = episodes,
                knownEpisodes = season.episodeCount,
                availableEpisodes = episodes.count { it.available },
            )
        }
        return catalogSeasons + withResume.filter { row -> data.catalog.none { it.seasonNumber == row.season } }
    }

    /**
     * The episode the card was opened from, built from the file name alone.
     *
     * This is what makes a card opened from the resume rail work for a torrent that is
     * no longer loaded: the episode is listed (marked as not downloaded, so no play
     * button) instead of the season showing up empty. When the file is mapped already,
     * the stored row wins and this adds nothing.
     */
    private fun resumeRow(
        file: TitleCard.ResumeFile,
        rows: List<SeriesBlockData.EpisodeSource>,
        progressByEpisode: Map<Long, List<SeriesBlockData.WatchProgress>>,
    ): EpisodeRow? {
        // The note carries its season and episode from the rail; parsing again is
        // only the fallback for a note built before it did.
        val parsed = EpisodeNameParser.parse(file.filePath)
        val season = file.season ?: parsed.season ?: return null
        val episode = file.episode ?: parsed.episode
        val known = rows.firstOrNull {
            it.seasonNumber == season && it.episodeNumber == episode
        }
        // The row already the file's own (mapped by an earlier open): listing it twice
        // would show one episode as two.
        if (known != null && known.episodeNumber != null) {
            val mapped = progressByEpisode[known.id]
            if (mapped != null) return null
        }
        return EpisodeRow(
            ref = EpisodeRef(season, episode, parsed.episodeEnd),
            name = null,
            airDate = null,
            runtimeMinutes = null,
            stillPath = null,
            // The note's own file is named even when the torrent does not hold it: the
            // name is what the rail showed and what the user recognizes.
            filePath = null,
            fileName = file.fileName,
            fileIndex = 0,
            torrentHash = null,
            progress = known?.let { progressByEpisode[it.id]?.firstOrNull()?.toEpisodeProgress() }
                ?: progressByEpisode.values.flatten()
                    .firstOrNull { it.filePath == file.filePath }
                    ?.toEpisodeProgress(),
        )
    }

    /**
     * The file the Watch button starts.
     *
     * The series continues where watching stopped: a half-watched episode wins, then
     * the first episode not watched to the end. Only when every available episode is
     * finished does it fall back to the first one, which is a re-watch.
     *
     * A series has more than one "continue" from then on: the button starts the next
     * episode, while each finished row stays playable and resumes at its own playhead
     * (see `EpisodeProgress`), because "watched to the end" is a share of the length
     * and the last minutes can still be worth finishing.
     */
    private fun continueRow(seasons: List<SeasonRow>): EpisodeRow? {
        val all = seasons.flatMap { it.episodes }
        val available = all.filter { it.available }
        return available.firstOrNull {
            it.progress?.started == true && it.progress.watchedToEnd == false
        }
            // A finished episode must not be the next step: otherwise a series with
            // episode 1 watched starts episode 1 again instead of 2.
            ?: available.firstOrNull { it.progress?.watchedToEnd != true }
            ?: available.firstOrNull()
    }

    /**
     * The next episode to watch across the catalog, even when it is not downloaded yet.
     *
     * Unlike [continueRow], this is not limited to available files: after season 1 is
     * finished and season 2 is still only in TMDB, the next step is season 2 episode 1.
     * Specials and season-pack rows are skipped because they have no positive episode
     * number.
     */
    private fun nextRow(seasons: List<SeasonRow>): EpisodeRow? {
        val numbered = seasons.flatMap { it.episodes }.filter { row ->
            val episode = row.ref.episode
            episode != null && episode > 0
        }
        return numbered.firstOrNull {
            it.progress?.started == true && it.progress.watchedToEnd == false
        } ?: numbered.firstOrNull { it.progress?.watchedToEnd != true }
    }

    /**
     * One file per episode, preferring an already watched file, then the largest.
     *
     * A pack can carry the same episode twice (two voice-overs); picking by history
     * first keeps the card pointing at what the user actually watched.
     */
    private fun bestFiles(
        mappings: Map<String, List<SeriesBlockData.FileMapping>>,
        filesByHash: Map<String, List<TorrentFile>>,
        progressByEpisode: Map<Long, List<SeriesBlockData.WatchProgress>>,
    ): Map<Long, TorrentFile> {
        val watchedPaths = progressByEpisode.values.flatten()
            .filter { it.watchCount > 0 }
            .map { it.torrentHash to it.filePath }
            .toSet()
        return mappings.values.flatten()
            .mapNotNull { mapping ->
                val file = filesByHash[mapping.torrentHash]
                    ?.firstOrNull { it.path == mapping.filePath }
                    ?: return@mapNotNull null
                mapping to file
            }
            .groupBy { it.first.episodeId }
            .mapValues { (_, candidates) ->
                // `groupBy` guarantees a non-empty list; the message names the episode
                // if that ever stops holding, instead of an opaque NPE.
                checkNotNull(
                    candidates.maxWithOrNull(
                        compareBy(
                            { (it.first.torrentHash to it.first.filePath) in watchedPaths },
                            { it.second.length },
                        ),
                    ),
                ) { "no candidate file for episode ${candidates.first().first.episodeId}" }.second
            }
    }

    private fun hashByFilePath(file: TorrentFile, mappings: Map<String, List<SeriesBlockData.FileMapping>>): String? =
        mappings.entries.firstOrNull { (_, rows) ->
            rows.any { it.filePath == file.path }
        }?.key

    private fun SeriesBlockData.WatchProgress.toEpisodeProgress() = EpisodeProgress(
        positionSeconds = positionSeconds,
        durationSeconds = durationSeconds,
        watchedToEnd = finished,
        lastWatchedAt = lastWatchedAt,
    )
}
