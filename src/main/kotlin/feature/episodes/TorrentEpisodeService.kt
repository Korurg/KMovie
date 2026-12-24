package com.github.korurg.feature.episodes

import com.github.korurg.feature.episodes.domain.TitleCard
import com.github.korurg.feature.episodes.domain.TitleEpisodes
import com.github.korurg.feature.tmdb.domain.TmdbSeason
import com.github.korurg.shared.episode.EpisodeNameParser
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.torrent.TorrentFile

/**
 * The two directions of the series block of a title card.
 *
 * Files become episodes ([mapFiles], [startFile]) and episodes become what the card
 * shows ([seriesBlock]). Three directions meet here, and each is optional:
 * - episodes the catalog knows ([TmdbSeason] list from TMDB, or nothing);
 * - episodes the torrents actually contain (parsed file names);
 * - how far each of them was watched (watch progress).
 *
 * That is what makes the card work with no TMDB key: with no catalog, the available
 * episodes are the whole catalog, and their names are simply absent. The task never
 * invents an episode that neither the catalog nor a file mentions.
 */
class TorrentEpisodeService(private val mapping: EpisodeFileService, private val blocks: SeriesBlockService) {

    /** Writes the mapping of one torrent's files to the title's episodes. */
    suspend fun mapFiles(
        titleId: Long,
        torrentHash: String,
        files: List<TorrentFile>,
        version: Int = EpisodeNameParser.VERSION,
    ): Int = mapping.mapFiles(titleId, torrentHash, files, version)

    /** The file the Watch button of a series starts. */
    suspend fun startFile(
        titleId: Long,
        torrentHash: String,
        files: List<TorrentFile>,
        continued: EpisodeRef? = null,
    ): TorrentFile? = mapping.startFile(titleId, torrentHash, files, continued)

    /** The file of exactly [episode], with no fallback to another episode. */
    suspend fun startEpisodeFile(
        titleId: Long,
        torrentHash: String,
        files: List<TorrentFile>,
        episode: EpisodeRef,
    ): TorrentFile? = mapping.startEpisodeFile(titleId, torrentHash, files, episode)

    /** The series block of a title. */
    suspend fun seriesBlock(
        titleId: Long,
        catalog: List<TmdbSeason>,
        filesByHash: Map<String, List<TorrentFile>>,
        language: Language,
        resumeFile: TitleCard.ResumeFile? = null,
    ): TitleEpisodes = blocks.build(titleId, catalog, filesByHash, language, resumeFile)
}
