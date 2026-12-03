package com.github.korurg.feature.episodes

import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.episodes.domain.EpisodeProgress
import com.github.korurg.feature.episodes.domain.EpisodeRef
import com.github.korurg.feature.episodes.domain.EpisodeRow
import com.github.korurg.feature.episodes.domain.SeasonRow
import com.github.korurg.feature.episodes.domain.TitleEpisodes
import com.github.korurg.tmdb.domain.TmdbSeason
import com.github.korurg.torrserver.api.response.TorrentFile
import com.github.korurg.torrserver.api.response.isVideo
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * Turns files and metadata into the series block of a title card.
 *
 * Three directions meet here, and the class treats each as optional:
 * - episodes the catalog knows ([TmdbSeason] list from TMDB, or nothing);
 * - episodes the torrents actually contain (parsed file names);
 * - how far each of them was watched (watch progress).
 *
 * That is what makes the card work with no TMDB key: with no catalog, the available
 * episodes are the whole catalog, and their names are simply absent. The task never
 * invents an episode that neither the catalog nor a file mentions.
 */
class TorrentEpisodeService(
    private val episodes: EpisodeRepository,
    private val progress: WatchProgressRepository,
) {

    /**
     * Writes the mapping of one torrent's files to its title's episodes.
     *
     * Called right after TorrServer reports the file list, so a pack's episodes are
     * known before anything is played: pressing Watch on episode 4 then picks the
     * fourth file instead of the largest one.
     *
     * Files that the parser could not place are skipped, never guessed.
     */
    suspend fun mapFiles(
        titleId: Long,
        torrentHash: String,
        files: List<TorrentFile>,
        version: Int = EpisodeNameParser.VERSION,
    ): Int = withContext(Dispatchers.IO) {
        val hash = torrentHash.lowercase()
        val mapped = runCatching {
            val known = episodes.episodesOf(titleId)
                .associateBy { it.seasonNumber to it.episodeNumber }
            var written = 0
            var moved = false
            files.filter { it.isVideo() }.forEach { file ->
                val parsed = EpisodeNameParser.parse(file.path)
                val season = parsed.season ?: return@forEach
                val ref = EpisodeRef(season, parsed.episode, parsed.episodeEnd)
                // The catalog row wins: an episode TMDB defined keeps its id, so the
                // progress already stored against it survives a re-parse.
                val episode = known[ref.season to ref.episode]
                    ?: episodes.episodeFor(titleId, ref)
                val current = episodes.fileMapping(hash, file.path)
                val repointed = current != null && current.episode.id != episode.id
                if (repointed || current == null ||
                    current.fileIndex != file.id || current.resolverVersion < version
                ) {
                    episodes.saveFileMapping(
                        episodeId = episode.id,
                        torrentHash = hash,
                        filePath = file.path,
                        fileIndex = file.id,
                        resolverVersion = version,
                    )
                }
                // A better parser moves the file to another episode, and the playhead
                // belongs to the file: without this the position stays on the row the
                // file no longer plays and the season shows it in the wrong place.
                if (repointed) {
                    progress.repointEpisode(hash, file.path, episode.id)
                    moved = true
                }
                written++
            }
            // Every file that moved left the season row of the older parser behind.
            // Nothing points at it any more, and it would otherwise be listed as an
            // episode with no file and no name.
            if (moved) {
                val watched = progress.byEpisodes(episodes.episodesOf(titleId).map { it.id }).keys
                episodes.pruneOrphanSeasonRows(titleId, watched)
            }
            written
        }.onFailure { logger.warn(it) { "database: cannot map torrent files to episodes" } }
        mapped.getOrDefault(0)
    }

    /**
     * The file the Watch button of a series starts.
     *
     * A season pack holds every episode, and the default "largest video" pick starts
     * whichever one is biggest — almost never the first. So the file is chosen by
     * episode instead: the one the series continues at, or, when nothing was watched
     * yet, the earliest episode the torrent holds. The mapping is written here, from
     * the file list the server just reported, so the choice survives on the card.
     *
     * Answers `null` for a torrent the parser cannot place (no season and episode in
     * its names) and for one with no video at all; the caller then falls back.
     */
    suspend fun startFile(
        titleId: Long,
        torrentHash: String,
        files: List<TorrentFile>,
        continued: com.github.korurg.feature.episodes.domain.EpisodeRef? = null,
    ): TorrentFile? = withContext(Dispatchers.IO) {
        runCatching { mapFiles(titleId, torrentHash, files) }
        val mappings = runCatching { episodes.fileMappings(listOf(torrentHash))[torrentHash.lowercase()] }
            .getOrDefault(emptyList())
            .orEmpty()
        if (mappings.isEmpty()) return@withContext null

        val rows = runCatching { episodes.episodesOf(titleId) }
            .getOrDefault(emptyList())
            .associateBy { it.id }
        // The episode to start from: the continued one, else the earliest the torrent
        // holds. A pack that does not contain the continued episode still starts
        // somewhere sensible instead of at whichever file is largest.
        val target = continued?.let { ref ->
            mappings.mapNotNull { rows[it.episode.id] }.firstOrNull {
                it.seasonNumber == ref.season && it.episodeNumber == ref.episode
            }
        } ?: mappings.mapNotNull { rows[it.episode.id] }
            .minWithOrNull(compareBy({ it.seasonNumber }, { it.episodeNumber ?: Int.MAX_VALUE }))
            ?: return@withContext null

        val paths = mappings.filter { it.episode.id == target.id }.map { it.filePath }.toSet()
        // The largest of the episode's files, so two voice-overs do not pick at random.
        files.filter { it.isVideo() && it.path in paths }.maxByOrNull { it.length }
    }

    /**
     * Re-reads the files of the given torrents when [filesByHash] already has them.
     *
     * Used when a title is opened: the mappings are refreshed only for torrents whose
     * parser version is older than the current one, so the query is cheap.
     */
    suspend fun refreshStale(
        titleId: Long,
        filesByHash: Map<String, List<TorrentFile>>,
        version: Int = EpisodeNameParser.VERSION,
    ): Unit = withContext(Dispatchers.IO) {
        val hashes = filesByHash.keys
        val stale = runCatching { episodes.staleMappings(hashes, version) }
            .getOrDefault(emptyList())
        if (stale.isEmpty() && filesByHash.isNotEmpty()) {
            // No mapping at all for a torrent that has files: first open after Watch.
            filesByHash.forEach { (hash, files) ->
                runCatching { mapFiles(titleId, hash, files, version) }
            }
            return@withContext
        }
        filesByHash.forEach { (hash, files) ->
            if (stale.any { it.torrentHash == hash.lowercase() }) {
                runCatching { mapFiles(titleId, hash, files, version) }
            }
        }
    }

    /**
     * The series block of a title: seasons from the catalog merged with what the
     * torrents hold and what was watched.
     *
     * [catalog] is TMDB's season list; when it is empty the parsed files are the
     * catalog. [filesByHash] maps every torrent of the title to its video files, which
     * is how a file is found for an episode before anything was ever played.
     */
    suspend fun seriesBlock(
        titleId: Long,
        catalog: List<TmdbSeason>,
        filesByHash: Map<String, List<TorrentFile>>,
        language: com.github.korurg.shared.language.Language,
        resumeFile: com.github.korurg.feature.episodes.domain.TitleCard.ResumeFile? = null,
    ): TitleEpisodes = withContext(Dispatchers.IO) {
        val rows = runCatching { episodes.episodesOf(titleId) }.getOrDefault(emptyList())
        val mappings = runCatching { episodes.fileMappings(filesByHash.keys) }.getOrDefault(emptyMap())
        val progressByEpisode = runCatching {
            progress.byEpisodes(rows.map { it.id })
        }.getOrDefault(emptyMap())
        val texts = runCatching { episodes.texts(rows.map { it.id }, language) }
            .getOrDefault(emptyMap())
        // A catalog episode the mapping has not reached yet can still be described:
        // the name lives on its own row, and the block finds it by season and number.
        val textByRef = rows.mapNotNull { row ->
            texts[row.id]?.let { text -> (row.seasonNumber to row.episodeNumber) to text }
        }.toMap()

        // File per episode: the largest video of the tournament wins, and a file that
        // was watched already is preferred over a file that was not.
        val fileByEpisode = bestFiles(mappings, filesByHash, progressByEpisode)

        // The file the card was opened from: the episode it names is listed even when
        // no torrent holds it yet, so a season is never empty just because the release
        // was not downloaded.
        val resumeEpisode = resumeFile?.let { resumeRow(it, rows, progressByEpisode) }

        val fromFiles = rows.groupBy { it.seasonNumber }.map { (season, seasonRows) ->
            val episodes = seasonRows.map { row ->
                val ref = EpisodeRef(row.seasonNumber, row.episodeNumber, row.episodeEndNumber)
                val file = fileByEpisode[row.id]
                val text = texts[row.id]
                EpisodeRow(
                    ref = ref,
                    name = text?.name,
                    airDate = text?.airDate,
                    runtimeMinutes = text?.runtimeMinutes,
                    stillPath = text?.stillPath,
                    filePath = file?.path,
                    fileIndex = file?.id ?: 0,
                    torrentHash = file?.let { hashByFilePath(file, mappings) },
                    progress = progressByEpisode[row.id]?.firstOrNull()?.toEpisodeProgress(),
                )
            }
            SeasonRow(
                season = season,
                name = catalog.firstOrNull { it.seasonNumber == season }?.name,
                airYear = catalog.firstOrNull { it.seasonNumber == season }?.airYear,
                episodes = episodes,
                knownEpisodes = catalog.firstOrNull { it.seasonNumber == season }?.episodeCount
                    ?: episodes.count { it.ref.episode != null },
                availableEpisodes = episodes.count { it.available },
            )
        }

        // A catalog season with no files is still a season: it says what is missing, and
        // every episode the catalog knows is listed without a play button.
        val withResume = fromFiles.toMutableList()
        if (resumeEpisode != null) {
            val seasonRows = withResume.firstOrNull { it.season == resumeEpisode.ref.season }
            val updated = if (seasonRows != null) {
                seasonRows.copy(
                    episodes = (seasonRows.episodes + resumeEpisode)
                        .distinctBy { it.ref }
                        .sortedBy { it.ref.episode ?: 0 },
                )
            } else {
                SeasonRow(
                    season = resumeEpisode.ref.season,
                    name = catalog.firstOrNull { it.seasonNumber == resumeEpisode.ref.season }?.name,
                    airYear = catalog.firstOrNull { it.seasonNumber == resumeEpisode.ref.season }?.airYear,
                    episodes = listOf(resumeEpisode),
                    knownEpisodes = 1,
                    availableEpisodes = 0,
                )
            }
            withResume.removeAll { it.season == resumeEpisode.ref.season }
            withResume += updated
        }
        val fileSeasons = withResume.associateBy { it.season }
        val merged = catalog.filter { it.episodeCount > 0 }.map { season ->
            val files = fileSeasons[season.seasonNumber]
            val known = (1..season.episodeCount).map { number ->
                val ref = EpisodeRef(season.seasonNumber, number)
                files?.episodes?.firstOrNull { it.ref == ref }
                    ?: EpisodeRow(
                        ref = ref,
                        name = textByRef[season.seasonNumber to number]?.name,
                        airDate = textByRef[season.seasonNumber to number]?.airDate,
                        runtimeMinutes = textByRef[season.seasonNumber to number]?.runtimeMinutes,
                        stillPath = textByRef[season.seasonNumber to number]?.stillPath,
                        filePath = null,
                        fileIndex = 0,
                        torrentHash = null,
                        progress = null,
                    )
            }
            // Files the catalog did not name (a special, an extra, a split) are kept
            // after the numbered ones instead of being dropped. Episode 0 is one of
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
        } + withResume.filter { row -> catalog.none { it.seasonNumber == row.season } }

        val ordered = merged.sortedBy { it.season }
        TitleEpisodes(
            seasons = ordered,
            continueWatching = continueRow(ordered),
        )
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
        file: com.github.korurg.feature.episodes.domain.TitleCard.ResumeFile,
        rows: List<com.github.korurg.database.entity.Episode>,
        progressByEpisode: Map<Long, List<com.github.korurg.database.entity.WatchProgress>>,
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
            it.progress?.started == true && it.progress?.watchedToEnd == false
        }
            // A finished episode must not be the next step: otherwise a series with
            // episode 1 watched starts episode 1 again instead of 2.
            ?: available.firstOrNull { it.progress?.watchedToEnd != true }
            ?: available.firstOrNull()
    }

    /**
     * One file per episode, preferring an already watched file, then the largest.
     *
     * A pack can carry the same episode twice (two voice-overs); picking by history
     * first keeps the card pointing at what the user actually watched.
     */
    private fun bestFiles(
        mappings: Map<String, List<com.github.korurg.database.entity.EpisodeFile>>,
        filesByHash: Map<String, List<TorrentFile>>,
        progressByEpisode: Map<Long, List<com.github.korurg.database.entity.WatchProgress>>,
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
            .groupBy { it.first.episode.id }
            .mapValues { (_, candidates) ->
                candidates.maxWithOrNull(
                    compareBy(
                        { (it.first.torrentHash to it.first.filePath) in watchedPaths },
                        { it.second.length },
                    )
                )!!.second
            }
    }

    private fun hashByFilePath(
        file: TorrentFile,
        mappings: Map<String, List<com.github.korurg.database.entity.EpisodeFile>>,
    ): String? = mappings.entries.firstOrNull { (_, rows) ->
        rows.any { it.filePath == file.path }
    }?.key

    private fun com.github.korurg.database.entity.WatchProgress.toEpisodeProgress() = EpisodeProgress(
        positionSeconds = positionSeconds,
        durationSeconds = durationSeconds,
        watchedToEnd = finished,
        lastWatchedAt = lastWatchedAt,
    )
}
