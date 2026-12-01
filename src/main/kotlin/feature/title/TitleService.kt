package com.github.korurg.feature.title

import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TmdbRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.entity.TitleOrigin
import com.github.korurg.feature.episodes.TorrentEpisodeService
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.episodes.domain.nameOf
import com.github.korurg.feature.episodes.domain.typeOf
import com.github.korurg.feature.episodes.domain.yearOf
import com.github.korurg.feature.title.domain.TitleTorrent
import com.github.korurg.shared.language.Language
import com.github.korurg.tmdb.domain.TmdbSeason
import com.github.korurg.tmdb.domain.TmdbTitleDetails
import com.github.korurg.torrserver.api.response.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * The title card's data layer: an entry point in, a stored title and its blocks out.
 *
 * Two rules keep the abstraction honest:
 * - a title exists as soon as the user opens it, whatever the source. A release-born
 *   title is stored with the name the parser read, so the card is usable with no TMDB
 *   key, no network and no metadata;
 * - opening never overwrites what is already known. TMDB fills a stored title's
 *   fields; a release name only fills what is still missing, so a re-open with a
 *   worse name cannot degrade a card TMDB already described.
 *
 * Everything here is best-effort around the database: a title that cannot be stored
 * still opens, because the card itself is built in memory by the builder.
 */
class TitleService(
    private val titles: TmdbRepository,
    private val episodes: EpisodeRepository,
    private val releases: ReleaseTorrentRepository,
    private val progress: WatchProgressRepository,
    private val torrentEpisodes: TorrentEpisodeService,
    private val tmdb: com.github.korurg.tmdb.TmdbService,
    private val language: () -> Language,
) {

    /**
     * The stored title for [target], creating it when it is new.
     *
     * A TMDB target is described with [details] when they are available; a release
     * target is stored as it is and gains its TMDB id later through [attachMetadata].
     */
    suspend fun ensureTitle(
        target: TitleTarget,
        details: TmdbTitleDetails? = null,
    ): com.github.korurg.database.entity.Title? = withContext(Dispatchers.IO) {
        runCatching {
            when (target) {
                is TitleTarget.Tmdb -> titles.saveTitle(
                    mediaType = target.type,
                    tmdbId = target.id.value,
                    translation = com.github.korurg.database.entity.TitleTranslation(
                        language = language(),
                        title = details?.title ?: target.title,
                        originalTitle = details?.originalTitle ?: target.originalTitle,
                        overview = details?.overview?.takeIf { it.isNotBlank() },
                    ),
                    posterPath = details?.posterPath,
                    backdropPath = details?.backdropPath,
                    releaseYear = details?.releaseYear ?: target.releaseYear,
                    voteAverage = details?.voteAverage,
                )

                is TitleTarget.Release -> titles.saveReleaseTitle(
                    mediaType = target.type,
                    name = target.name,
                    year = target.year,
                    language = language(),
                )

                // A resume note usually belongs to a title that already exists: the
                // torrent's release link is the authority, and a second row keyed by
                // the file name would split the very card the rail opened.
                is TitleTarget.Resume -> titleOfResume(target.torrentHash, target.filePath)
                    ?: titles.saveReleaseTitle(
                        mediaType = target.type,
                        name = target.name,
                        year = target.year,
                        language = language(),
                    )
            }
        }.onFailure { logger.warn(it) { "database: cannot store the open title" } }
            .getOrNull()
    }

    /**
     * The title a release belongs to, created from the release name when the library
     * does not know it yet.
     *
     * Called on Watch, so the library gains a row exactly when the user commits to
     * watching, and the release is linked in the same breath.
     */
    suspend fun titleForRelease(releaseTitle: String?, mediaType: com.github.korurg.shared.media.MediaType) =
        withContext(Dispatchers.IO) {
            runCatching {
                val parsed = com.github.korurg.jackett.ReleaseTitleParser.parse(releaseTitle)
                val name = parsed.name ?: releaseTitle?.takeIf { it.isNotBlank() } ?: return@runCatching null
                titles.saveReleaseTitle(
                    mediaType = mediaType,
                    name = name,
                    year = parsed.year,
                    language = language(),
                )
            }.onFailure { logger.warn(it) { "database: cannot store a release-born title" } }
                .getOrNull()
        }

    /**
     * Points a stored title at its TMDB id and fills it with catalog details.
     *
     * This is the merge of the chosen hybrid policy: a title first known only as a
     * release keeps its row, its releases and its history, and becomes a TMDB title.
     */
    suspend fun attachMetadata(
        title: com.github.korurg.database.entity.Title,
        details: TmdbTitleDetails,
    ): com.github.korurg.database.entity.Title = withContext(Dispatchers.IO) {
        runCatching {
            titles.attachTmdbId(title, details.id.value)
            titles.saveTitle(
                mediaType = details.type,
                tmdbId = details.id.value,
                translation = com.github.korurg.database.entity.TitleTranslation(
                    language = language(),
                    title = details.title,
                    originalTitle = details.originalTitle,
                    overview = details.overview.takeIf { it.isNotBlank() },
                ),
                posterPath = details.posterPath,
                backdropPath = details.backdropPath,
                releaseYear = details.releaseYear,
                voteAverage = details.voteAverage,
            )
        }.onFailure { logger.warn(it) { "database: cannot attach TMDB metadata" } }
            .getOrDefault(title)
    }

    /** Torrent hashes behind a title, which is how its episode list is found. */
    suspend fun hashesOf(titleId: Long): List<String> = withContext(Dispatchers.IO) {
        val releaseIds = titles.releaseIdsOf(listOf(titleId))[titleId].orEmpty()
        if (releaseIds.isEmpty()) return@withContext emptyList()
        runCatching { releases.hashesForReleases(releaseIds) }.getOrDefault(emptyList())
    }

    /**
     * Torrents the library holds for a title, newest first.
     *
     * This is the card's "which torrent is this title right now" block: the release
     * supplies the tracker and the quality the server does not know, the torrent row
     * supplies the server's own name and size. A torrent with no release behind it
     * (added by hand) belongs to no title and is not listed.
     */
    suspend fun torrentsOf(titleId: Long): List<TitleTorrent> = withContext(Dispatchers.IO) {
        runCatching {
            val releaseIds = titles.releaseIdsOf(listOf(titleId))[titleId].orEmpty()
            if (releaseIds.isEmpty()) return@runCatching emptyList()
            val hashes = releases.hashesForReleases(releaseIds)
            if (hashes.isEmpty()) return@runCatching emptyList()
            releases.linkedByHashes(hashes).values
                .map { joined ->
                    TitleTorrent(
                        hash = joined.torrent.hash,
                        title = joined.torrent.title,
                        tracker = joined.release.tracker,
                        quality = joined.release.quality?.label,
                        sizeBytes = joined.torrent.sizeBytes ?: joined.release.sizeBytes,
                        addedAt = joined.torrent.addedAt,
                    )
                }
                .sortedByDescending { it.addedAt ?: 0L }
        }.onFailure { logger.warn(it) { "database: cannot read the torrents of a title" } }
            .getOrDefault(emptyList())
    }

    /**
     * Which torrent file the Watch button should start for a series.
     *
     * A film is one file and needs nothing here; a series continues at an episode, and
     * a season pack holds all of them — so the file is picked by the episode the card
     * continues at (or the earliest one in the pack when nothing was watched), not by
     * the largest file. Returns `null` for a film, for a torrent with no episode in its
     * names and for one with no video, which makes the caller fall back to the default
     * pick.
     */
    suspend fun startFileOf(
        titleId: Long,
        torrentHash: String,
        files: List<TorrentFile>,
        continued: com.github.korurg.feature.episodes.domain.EpisodeRef?,
    ): TorrentFile? = withContext(Dispatchers.IO) {
        runCatching { torrentEpisodes.startFile(titleId, torrentHash, files, continued) }.getOrNull()
    }

    /**
     * The compiled series block of a title; empty for a film.
     *
     * [filesByHash] is the whole file list of every torrent of the title, not only the
     * chosen video: the parser finds the episodes in the pack, and the mapping is
     * written here so the list is usable on the first open, before any playback.
     */
    suspend fun episodesOf(
        titleId: Long,
        details: TmdbTitleDetails?,
        filesByHash: Map<String, List<TorrentFile>>,
        resumeFile: com.github.korurg.feature.episodes.domain.TitleCard.ResumeFile? = null,
    ) = withContext(Dispatchers.IO) {
        filesByHash.forEach { (hash, files) ->
            runCatching { torrentEpisodes.mapFiles(titleId, hash, files) }
        }
        torrentEpisodes.seriesBlock(
            titleId = titleId,
            catalog = details?.seasons.orEmpty(),
            filesByHash = filesByHash,
            language = language(),
            resumeFile = resumeFile,
        )
    }

    /** The stored title a resume note's torrent belongs to, if the library knows it. */
    suspend fun titleOfResume(
        torrentHash: String,
        filePath: String,
    ): com.github.korurg.database.entity.Title? = withContext(Dispatchers.IO) {
        runCatching {
            val releases = releases.releasesByHashes(listOf(torrentHash))[torrentHash.lowercase()].orEmpty()
            if (releases.isEmpty()) return@runCatching null
            titles.titlesByReleaseIds(releases.map { it.id }).values.firstOrNull()
        }.getOrNull()
    }

    /**
     * The TMDB id behind a card entry point, when the library already knows it.
     *
     * This is what makes a card opened from the resume rail show the same metadata its
     * poster on the home rail came from: the torrent is linked to a stored title, and
     * the title carries its external id.
     */
    suspend fun tmdbTargetOf(target: TitleTarget): TitleTarget.Tmdb? = withContext(Dispatchers.IO) {
        runCatching {
            val row = when (target) {
                is TitleTarget.Tmdb -> return@withContext target
                is TitleTarget.Resume -> titleOfResume(target.torrentHash, target.filePath)
                is TitleTarget.Release -> titles.byNameKey(target.type, target.name, target.year)
            }
            val tmdbId = row?.let { titles.tmdbId(it.id) }
                // A release-born title nobody matched yet: the name it was stored
                // under is what finds it in the catalog, and the match is remembered
                // on the row so the next open does not search again.
                ?: findInTmdb(target)?.let { found ->
                    row?.let { attachTmdbIdAndDescribe(it, found) }
                    found.id.value
                }
                ?: return@runCatching null
            val type = row?.mediaType ?: target.typeOf()
            TitleTarget.Tmdb(
                id = com.github.korurg.shared.id.TmdbId(tmdbId),
                type = type,
                title = row?.let { titles.translation(it.id, language())?.name } ?: target.nameOf(),
                originalTitle = row?.let { titles.translation(it.id, language())?.originalTitle },
                releaseYear = row?.releaseYear ?: target.yearOf(),
            )
        }.getOrNull()
    }

    /**
     * The best catalog match for a card entry point, searched by its name.
     *
     * The year narrows the match because a remake shares the name; when nothing
     * matches the name exactly, the first result is still better than no metadata at
     * all, since the user opened that title deliberately.
     */
    private suspend fun findInTmdb(target: TitleTarget): com.github.korurg.tmdb.domain.TmdbTitle? {
        val name = target.nameOf().takeIf { it.isNotBlank() } ?: return null
        if (!tmdb.available) return null
        val results = runCatching { tmdb.search(name) }.getOrNull().orEmpty()
        if (results.isEmpty()) return null
        val sameType = results.filter { it.type == target.typeOf() }
        val candidates = sameType.ifEmpty { results }
        val year = target.yearOf()
        return candidates.firstOrNull { year != null && it.releaseYear == year }
            ?: candidates.firstOrNull { it.title.equals(name, ignoreCase = true) }
            ?: candidates.first()
    }

    /**
     * Remembers a performed match: the stored title gains its TMDB id and the basic
     * fields, so the next open is a single lookup and the poster survives a restart.
     */
    private suspend fun attachTmdbIdAndDescribe(
        row: com.github.korurg.database.entity.Title,
        found: com.github.korurg.tmdb.domain.TmdbTitle,
    ) {
        runCatching {
            titles.attachTmdbId(row, found.id.value)
            titles.saveTitle(
                mediaType = found.type,
                tmdbId = found.id.value,
                translation = com.github.korurg.database.entity.TitleTranslation(
                    language = language(),
                    title = found.title,
                    originalTitle = found.originalTitle,
                    overview = found.overview.takeIf { it.isNotBlank() },
                ),
                posterPath = found.posterPath,
                backdropPath = found.backdropPath,
                releaseYear = found.releaseYear,
                voteAverage = found.voteAverage,
            )
        }
    }

    /** A stored title by its row id, used when the card watches a release. */
    suspend fun titleById(id: Long) = withContext(Dispatchers.IO) {
        runCatching { titles.titleById(id) }.getOrNull()
    }

    /**
     * Fills [episode_translation] with the catalog's episode names.
     *
     * The names are fetched once per season and stored, so the card shows them offline
     * and a language switch re-reads only what it does not have. A title with no TMDB
     * id, or a film, simply has nothing to fetch: the block then shows numbers only.
     */
    suspend fun fillEpisodeNames(
        titleId: Long,
        details: TmdbTitleDetails?,
    ): Unit = withContext(Dispatchers.IO) {
        val type = details?.type ?: return@withContext
        if (type != com.github.korurg.shared.media.MediaType.TV) return@withContext
        val tmdbId = details.id
        val seasons = details.seasons.filter { it.episodeCount > 0 }
        if (seasons.isEmpty()) return@withContext
        val language = language()

        seasons.forEach { season ->
            val rows = runCatching { episodes.episodesOf(titleId) }
                .getOrDefault(emptyList())
                .filter { it.seasonNumber == season.seasonNumber }
            // A season already described in this language is not fetched again: the
            // names rarely change, and a card opened twice must not hit the API twice.
            val described = rows.isNotEmpty() && rows.all { row ->
                episodes.texts(listOf(row.id), language)[row.id]?.name != null
            }
            if (described) return@forEach

            val fetched = runCatching { tmdb.episodes(type, tmdbId, season.seasonNumber) }
                .onFailure { logger.warn(it) { "tmdb: cannot load season ${season.seasonNumber}" } }
                .getOrDefault(emptyList())
            if (fetched.isEmpty()) return@forEach

            // The episode rows come from the catalog list, so an episode TMDB names
            // but no file holds is still there to be described.
            val saved = episodes.saveEpisodes(
                titleId = titleId,
                refs = fetched.map {
                    com.github.korurg.feature.episodes.domain.EpisodeRef(
                        season = it.seasonNumber,
                        episode = it.episodeNumber,
                    )
                },
            ).associateBy { it.episodeNumber }
            fetched.forEach { episode ->
                val row = saved[episode.episodeNumber] ?: return@forEach
                episodes.saveText(
                    episodeId = row.id,
                    language = language,
                    name = episode.name,
                    overview = episode.overview,
                    airDate = episode.airDate,
                    runtimeMinutes = episode.runtimeMinutes,
                    stillPath = episode.stillPath,
                )
            }
        }
    }

    /** Catalogue seasons of a title, whether or not any file exists for them. */
    fun catalogueSeasons(details: TmdbTitleDetails?): List<TmdbSeason> = details?.seasons.orEmpty()

    /** The stored title is release-born: TMDB has not described it yet. */
    fun isReleaseBorn(title: com.github.korurg.database.entity.Title): Boolean =
        title.origin == TitleOrigin.RELEASE
}
