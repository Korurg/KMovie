package com.github.korurg.feature.title.screen

import com.github.korurg.feature.episodes.EpisodeCatalogService
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.title.TitleService
import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitleCatalogUpdate
import com.github.korurg.feature.title.domain.TitleLoadError
import com.github.korurg.feature.tmdb.TmdbCatalogService
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.error.TmdbAuthException
import com.github.korurg.shared.error.TmdbUnreachableException
import com.github.korurg.shared.error.TorrServerUnavailableException
import com.github.korurg.shared.error.findCause
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

private val logger = KotlinLogging.logger {}

/** Resolves the TMDB details, episodes and files the title card needs. */
internal class TitleScenarioLoadingService(
    private val titleService: TitleService,
    private val episodes: EpisodeCatalogService,
    private val tmdbCatalog: TmdbCatalogService,
    private val torrServer: TorrServerService,
) {
    /** Emits when stored TMDB details or episodes are updated in the background. */
    val catalogUpdates: Flow<TitleCatalogUpdate>
        get() = merge(
            tmdbCatalog.updates.map { update -> TitleCatalogUpdate(update.key) },
            episodes.updates.map { update -> TitleCatalogUpdate(update.key) },
        )

    suspend fun loadDetails(resolved: TitleTarget.Tmdb?): Pair<TmdbTitleDetails?, TitleLoadError?> {
        if (resolved == null) return null to null
        var details: TmdbTitleDetails? = null
        var error: TitleLoadError? = null
        runCatchingCancellable { tmdbCatalog.details(resolved.type, resolved.id, titleService.language) }
            .onSuccess { details = it }
            .onFailure { failure ->
                when {
                    failure.findCause<TmdbUnreachableException>() != null -> {
                        logger.warn(failure) {
                            "tmdb: cannot load details for ${resolved.type.apiValue}/${resolved.id.value}"
                        }
                        error = TitleLoadError.TMDB_UNREACHABLE
                    }

                    failure.findCause<TmdbAuthException>() != null && !tmdbCatalog.available -> {
                        logger.debug { "tmdb: details are not loaded, the integration is not configured" }
                    }

                    else -> {
                        logger.error(failure) {
                            "tmdb: details request failed for ${resolved.type.apiValue}/${resolved.id.value}"
                        }
                        error = TitleLoadError.TMDB_DETAILS_FAILED
                    }
                }
            }
        return details to error
    }

    suspend fun resolveResumeFileIndex(resume: TitleCardModel.ResumeFile?): Int {
        if (resume == null) return 0
        val index = runCatchingCancellable {
            torrServer.status(resume.torrentHash)?.allFiles
                ?.firstOrNull { it.path == resume.filePath }?.id
        }.onFailure { error ->
            if (error.findCause<TorrServerUnavailableException>() != null) {
                logger.debug(error) { "torrserver: cannot resolve the resume file" }
            } else {
                logger.error(error) { "torrserver: cannot resolve the resume file" }
            }
        }.getOrNull() ?: 0
        if (index == 0) {
            logger.debug { "torrserver: resume file not found in torrent" }
        }
        return index
    }

    /**
     * Files TorrServer holds for the title's torrents, keyed by hash.
     *
     * Only the video files are kept: the mapping is about what can be played, and a series
     * pack is mostly subtitles and samples. A torrent that is not in the server yet simply
     * has no entry, which reads as "not downloaded".
     */
    suspend fun filesOf(titleId: Long): Map<String, List<TorrentFile>> {
        val hashes = titleService.hashesOf(titleId)
        if (hashes.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, List<TorrentFile>>()
        hashes.forEach { hash ->
            val status = runCatchingCancellable { torrServer.status(hash) }
                .onFailure { error ->
                    if (error.findCause<TorrServerUnavailableException>() != null) {
                        logger.debug(error) { "torrserver: cannot read files of torrent" }
                    } else {
                        logger.error(error) { "torrserver: cannot read files of torrent" }
                    }
                }
                .getOrNull()
            if (status == null) {
                logger.debug { "torrserver: torrent is not loaded" }
            }
            val files = status?.files.orEmpty()
            // The parser needs the whole list, including samples: skipping a small video
            // is what leaves an episode without a file.
            if (files.isNotEmpty()) result[hash] = files
        }
        return result
    }
}
