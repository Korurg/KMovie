package com.github.korurg.feature.library

import com.github.korurg.database.TitleRepository
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.TitleSaveRequest
import com.github.korurg.database.domain.application.TitleTranslation
import com.github.korurg.feature.library.domain.LibraryFailure
import com.github.korurg.feature.library.domain.LibraryResult
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.feature.torrserver.domain.AddTorrentFailure
import com.github.korurg.feature.torrserver.domain.AddTorrentResult
import com.github.korurg.feature.torrserver.domain.TorrentSnapshot
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.torrent.TorrentFile
import com.github.korurg.shared.torrent.pickVideo
import io.github.oshai.kotlinlogging.KotlinLogging

private val logger = KotlinLogging.logger {}

/**
 * Adds a release the user picked to the library.
 *
 * This is the join that used to live inside `LibraryAddService`: a Jackett release, a
 * TMDB title and a TorrServer torrent, with the first two written to the database. The
 * TorrServer client is one line of it, so the integration stays unaware of what a
 * release or a title is, and the Jackett/TMDB knowledge stays in this feature.
 *
 * The row is written before the server is touched: it survives a failed add, so the
 * user's choice is not lost when TorrServer is down.
 */
class LibraryService(
    private val addService: LibraryAddService,
    private val titles: TitleRepository,
    /** Language the title's name and description are stored in. */
    private val language: () -> Language,
) {
    /**
     * Adds [result] and resolves the file to play.
     *
     * [title] is the stored title the release was picked for; it is linked so the card
     * shows the release later. [pick] chooses the file, which for a season pack is the
     * episode the series continues at rather than the largest file.
     */
    suspend fun add(
        result: SearchResult,
        title: TitleRecord? = null,
        details: TmdbTitleDetails? = null,
        pick: suspend (TorrentSnapshot, List<TorrentFile>) -> TorrentFile? = { _, files ->
            files.pickVideo()
        },
    ): LibraryResult {
        if (details != null) {
            // The chosen TMDB title enters the library with the release.
            storeDetails(title, details)
        }
        return when (val outcome = addService.addAndResolve(result, title = title, pick = pick)) {
            is AddTorrentResult.Ready -> LibraryResult.Added(outcome.status.hash, outcome.video.path, outcome.video.id)
            is AddTorrentResult.NoVideo -> LibraryResult.Failed(LibraryFailure.NO_VIDEO)
            is AddTorrentResult.Failed -> LibraryResult.Failed(outcome.reason.toLibraryFailure())
        }
    }

    /** Stored title by its row id, used when the watch pipeline links a release. */
    fun titleById(titleId: Long): TitleRecord? = titles.titleById(titleId)

    private fun AddTorrentFailure.toLibraryFailure(): LibraryFailure = when (this) {
        AddTorrentFailure.NO_LINK -> LibraryFailure.NO_LINK
        AddTorrentFailure.IN_PROGRESS -> LibraryFailure.IN_PROGRESS
        AddTorrentFailure.SERVER_UNAVAILABLE -> LibraryFailure.SERVER_UNAVAILABLE
        AddTorrentFailure.REQUEST_REJECTED -> LibraryFailure.REQUEST_REJECTED
        AddTorrentFailure.UNEXPECTED -> LibraryFailure.UNEXPECTED
    }

    /**
     * Stores [details] and links them to the release when [title] is known.
     *
     * The add service writes the release and its link, but a title picked directly in
     * TMDB carries metadata the release does not: the name, the poster and the year are
     * kept so the card opens with them while the torrent downloads.
     */
    private fun storeDetails(title: TitleRecord?, details: TmdbTitleDetails) {
        if (title == null) return
        runCatching {
            titles.saveTitle(
                TitleSaveRequest(
                    mediaType = details.type,
                    tmdbId = details.id.value,
                    translation = TitleTranslation(
                        language = language(),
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
        }.onFailure { logger.error(it) { "database: cannot save title details" } }
    }
}
