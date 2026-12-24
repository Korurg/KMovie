package com.github.korurg.feature.episodes

import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.EpisodeFileMappingRequest
import com.github.korurg.database.domain.application.EpisodeFileRecord
import com.github.korurg.database.domain.application.EpisodeKey
import com.github.korurg.database.domain.application.EpisodeRecord
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.episode.EpisodeNameParser
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.torrent.TorrentFile
import com.github.korurg.shared.torrent.isVideo
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * Writes and reads the relation "this torrent file plays that episode".
 *
 * Kept apart from [TorrentEpisodeService]: the mapping is what makes a pack's episodes
 * known, and the series block only reads what is already there.
 */
class EpisodeFileService(
    private val episodes: EpisodeRepository,
    private val progress: WatchProgressRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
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
    ): Int = withContext(ioDispatcher) {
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
                val key = EpisodeKey(season = ref.season, episode = ref.episode, episodeEnd = ref.episodeEnd)
                val episode = known[ref.season to ref.episode]
                    ?: episodes.episodeFor(titleId, key)
                val current = episodes.fileMapping(hash, file.path)
                val repointed = current != null && current.episodeId != episode.id
                if (needsMapping(current, file.id, version) || repointed) {
                    episodes.saveFileMapping(
                        EpisodeFileMappingRequest(
                            episodeId = episode.id,
                            torrentHash = hash,
                            filePath = file.path,
                            fileIndex = file.id,
                            resolverVersion = version,
                        ),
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
        }.onFailure { logger.error(it) { "database: cannot map torrent files to episodes" } }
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
        continued: EpisodeRef? = null,
    ): TorrentFile? = withContext(ioDispatcher) {
        val loaded = loadStartMappings(titleId, torrentHash, files) ?: return@withContext null
        val rows = loaded.mappedRows()
        // The episode to start from: the continued one, else the earliest the torrent
        // holds. A pack that does not contain the continued episode still starts
        // somewhere sensible instead of at whichever file is largest.
        val target = continued?.let { ref ->
            rows.firstOrNull {
                it.seasonNumber == ref.season && it.episodeNumber == ref.episode
            }
        } ?: rows.minWithOrNull(compareBy({ it.seasonNumber }, { it.episodeNumber ?: Int.MAX_VALUE }))
            ?: return@withContext null
        loaded.fileOf(target, files)
    }

    /**
     * The file of exactly [episode], with no fallback to another episode.
     *
     * A launch from one episode row must never start a different episode of the same
     * season pack, so an absent episode answers `null` instead of the earliest file.
     */
    suspend fun startEpisodeFile(
        titleId: Long,
        torrentHash: String,
        files: List<TorrentFile>,
        episode: EpisodeRef,
    ): TorrentFile? = withContext(ioDispatcher) {
        val episodeNumber = episode.episode ?: return@withContext null
        val loaded = loadStartMappings(titleId, torrentHash, files) ?: return@withContext null
        val target = loaded.mappedRows().firstOrNull {
            it.seasonNumber == episode.season && it.episodeNumber == episodeNumber
        } ?: return@withContext null
        loaded.fileOf(target, files)
    }

    private suspend fun loadStartMappings(
        titleId: Long,
        torrentHash: String,
        files: List<TorrentFile>,
    ): StartMappings? {
        runCatchingCancellable { mapFiles(titleId, torrentHash, files) }
            .onFailure { logger.error(it) { "episodes: cannot map files before picking the start file" } }
        val mappings = runCatching { episodes.fileMappings(listOf(torrentHash))[torrentHash.lowercase()] }
            .onFailure { logger.error(it) { "database: cannot read episode file mappings" } }
            .getOrDefault(emptyList())
            .orEmpty()
        if (mappings.isEmpty()) return null

        val rows = runCatching { episodes.episodesOf(titleId) }
            .onFailure { logger.error(it) { "database: cannot read episodes of title $titleId" } }
            .getOrDefault(emptyList())
            .associateBy { it.id }
        return StartMappings(mappings, rows)
    }

    private fun StartMappings.mappedRows(): List<EpisodeRecord> = mappings.mapNotNull { rows[it.episodeId] }

    private fun StartMappings.fileOf(target: EpisodeRecord, files: List<TorrentFile>): TorrentFile? {
        val paths = mappings.filter { it.episodeId == target.id }.map { it.filePath }.toSet()
        // The largest of the episode's files, so two voice-overs do not pick at random.
        return files.filter { it.isVideo() && it.path in paths }.maxByOrNull { it.length }
    }

    private data class StartMappings(val mappings: List<EpisodeFileRecord>, val rows: Map<Long, EpisodeRecord>)

    private fun needsMapping(current: EpisodeFileRecord?, fileIndex: Int, version: Int): Boolean =
        current == null || current.fileIndex != fileIndex || current.resolverVersion < version
}
