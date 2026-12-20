package com.github.korurg.feature.title

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TitleLinksRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.domain.TitleRecord
import com.github.korurg.database.domain.TitleSaveRequest
import com.github.korurg.database.domain.TitleTranslation
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.title.domain.TitleTorrent
import com.github.korurg.feature.title.mapper.toEpisodeTarget
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.language.Language
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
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
    private val titles: TitleRepository,
    private val links: TitleLinksRepository,
    private val releases: ReleaseTorrentRepository,
    private val matcher: TmdbTitleMatcherService,
    language: () -> Language,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val languageProvider: () -> Language = language

    /** The language the card's translations are read and written in. */
    val language: Language get() = languageProvider()

    /**
     * The stored title for [target], creating it when it is new.
     *
     * A TMDB target is described with [details] when they are available; a release
     * target is stored as it is and gains its TMDB id later through [attachMetadata].
     */
    suspend fun ensureTitle(target: TitleOpenTarget, details: TmdbTitleDetails? = null): TitleRecord? =
        ensureTitle(target.toEpisodeTarget(), details)

    /** The stored title for an episodes-feature target. */
    suspend fun ensureTitle(target: TitleTarget, details: TmdbTitleDetails? = null): TitleRecord? =
        withContext(ioDispatcher) {
            runCatchingCancellable {
                when (target) {
                    is TitleTarget.Tmdb -> titles.saveTitle(
                        TitleSaveRequest(
                            mediaType = target.type,
                            tmdbId = target.id.value,
                            translation = TitleTranslation(
                                language = language,
                                title = details?.title ?: target.title,
                                originalTitle = details?.originalTitle ?: target.originalTitle,
                                overview = details?.overview?.takeIf { it.isNotBlank() },
                            ),
                            posterPath = details?.posterPath,
                            backdropPath = details?.backdropPath,
                            releaseYear = details?.releaseYear ?: target.releaseYear,
                            voteAverage = details?.voteAverage,
                        ),
                    )

                    is TitleTarget.Release -> titles.saveReleaseTitle(
                        mediaType = target.type,
                        name = target.name,
                        year = target.year,
                        language = language,
                    )

                    // A resume note usually belongs to a title that already exists: the
                    // torrent's release link is the authority, and a second row keyed by
                    // the file name would split the very card the rail opened.
                    is TitleTarget.Resume -> titleOfResume(target.torrentHash)
                        ?: titles.saveReleaseTitle(
                            mediaType = target.type,
                            name = target.name,
                            year = target.year,
                            language = language,
                        )
                }
            }.onFailure { logger.error(it) { "database: cannot store the open title" } }
                .getOrNull()
        }

    /**
     * Points a stored title at its TMDB id and fills it with catalog details.
     *
     * This is the merge of the chosen hybrid policy: a title first known only as a
     * release keeps its row, its releases and its history, and becomes a TMDB title.
     */
    suspend fun attachMetadata(title: TitleRecord, details: TmdbTitleDetails): TitleRecord = withContext(ioDispatcher) {
        runCatchingCancellable {
            titles.attachTmdbId(title, details.id.value)
            titles.saveTitle(
                TitleSaveRequest(
                    mediaType = details.type,
                    tmdbId = details.id.value,
                    translation = TitleTranslation(
                        language = language,
                        title = details.title,
                        originalTitle = details.originalTitle,
                        overview = details.overview.takeIf { it.isNotBlank() },
                    ),
                    posterPath = details.posterPath,
                    backdropPath = details.backdropPath,
                    releaseYear = details.releaseYear,
                    voteAverage = details.voteAverage,
                ),
            )
        }.onFailure { logger.error(it) { "database: cannot attach TMDB metadata" } }
            .getOrDefault(title)
    }

    /** Torrent hashes behind a title, which is how its episode list is found. */
    suspend fun hashesOf(titleId: Long): List<String> = withContext(ioDispatcher) {
        runCatchingCancellable {
            val releaseIds = links.releaseIdsOf(listOf(titleId))[titleId].orEmpty()
            if (releaseIds.isEmpty()) return@runCatchingCancellable emptyList()
            releases.hashesForReleases(releaseIds)
        }.onFailure { logger.error(it) { "database: cannot read torrent hashes for title $titleId" } }
            .getOrDefault(emptyList())
    }

    /**
     * Torrents the library holds for a title, newest first.
     *
     * This is the card's "which torrent is this title right now" block: the release
     * supplies the tracker and the quality the server does not know, the torrent row
     * supplies the server's own name and size. A torrent with no release behind it
     * (added by hand) belongs to no title and is not listed.
     */
    suspend fun torrentsOf(titleId: Long): List<TitleTorrent> = withContext(ioDispatcher) {
        runCatchingCancellable {
            val releaseIds = links.releaseIdsOf(listOf(titleId))[titleId].orEmpty()
            if (releaseIds.isEmpty()) return@runCatchingCancellable emptyList()
            val hashes = releases.hashesForReleases(releaseIds)
            if (hashes.isEmpty()) return@runCatchingCancellable emptyList()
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
        }.onFailure { logger.error(it) { "database: cannot read the torrents of a title" } }
            .getOrDefault(emptyList())
    }

    /**
     * The stored title a torrent belongs to, if the library knows it.
     *
     * The release link is per torrent, not per file: every file of a torrent belongs
     * to the same title, so a file path says nothing extra here.
     */
    suspend fun titleOfResume(torrentHash: String): TitleRecord? = withContext(ioDispatcher) {
        runCatchingCancellable {
            val releases = releases.releasesByHashes(listOf(torrentHash))[torrentHash.lowercase()].orEmpty()
            if (releases.isEmpty()) return@runCatchingCancellable null
            links.titlesByReleaseIds(releases.map { it.id }).values.firstOrNull()
        }.onFailure { logger.error(it) { "database: cannot find the title of the torrent" } }
            .getOrNull()
    }

    /**
     * The TMDB id behind a card entry point, when the library already knows it.
     *
     * This is what makes a card opened from the resume rail show the same metadata its
     * poster on the home rail came from: the torrent is linked to a stored title, and
     * the title carries its external id.
     */
    suspend fun tmdbTargetOf(target: TitleOpenTarget): TitleTarget.Tmdb? = tmdbTargetOf(target.toEpisodeTarget())

    /** The TMDB id behind an episodes-feature target, when the library already knows it. */
    suspend fun tmdbTargetOf(target: TitleTarget): TitleTarget.Tmdb? = withContext(ioDispatcher) {
        if (target is TitleTarget.Tmdb) return@withContext target
        runCatchingCancellable {
            val row: TitleRecord? = when (target) {
                is TitleTarget.Tmdb -> null
                is TitleTarget.Resume -> titleOfResume(target.torrentHash)
                is TitleTarget.Release -> titles.byNameKey(target.type, target.name, target.year)
            }
            val tmdbId = resolveTmdbId(row, target)
            if (tmdbId == null) {
                null
            } else {
                val type = row?.mediaType ?: target.type
                TitleTarget.Tmdb(
                    id = TmdbId(tmdbId),
                    type = type,
                    title = row?.let { links.translation(it.id, language)?.name } ?: target.name,
                    originalTitle = row?.let { links.translation(it.id, language)?.originalTitle },
                    releaseYear = row?.releaseYear ?: target.year,
                )
            }
        }.onFailure { logger.error(it) { "database: cannot resolve the TMDB target" } }
            .getOrNull()
    }

    // A release-born title nobody matched yet: the name it was stored under is what
    // finds it in the catalog, and the match is remembered on the row so the next
    // open does not search again.
    private suspend fun resolveTmdbId(row: TitleRecord?, target: TitleTarget): Long? = row?.let { titles.tmdbId(it.id) }
        ?: matcher.find(target)?.let { found ->
            row?.let { matcher.attach(it, found) }
            found.id.value
        }

    /** A stored title by its row id, used when the card watches a release. */
    suspend fun titleById(id: Long): TitleRecord? = withContext(ioDispatcher) {
        runCatchingCancellable { titles.titleById(id) }
            .onFailure { logger.error(it) { "database: cannot read title $id" } }
            .getOrNull()
    }

    /** The stored title is release-born: TMDB has not described it yet. */
    fun isReleaseBorn(title: TitleRecord): Boolean = title.releaseBorn
}
