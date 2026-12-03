package com.github.korurg.ui.tmdb

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.github.korurg.feature.episodes.EpisodeNameParser
import com.github.korurg.feature.episodes.TitleCardBuilder
import com.github.korurg.feature.episodes.domain.EpisodeRow
import com.github.korurg.feature.episodes.domain.TitleCard
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.episodes.domain.facts
import com.github.korurg.feature.title.TitleService
import com.github.korurg.jackett.JackettNotConfiguredException
import com.github.korurg.jackett.SearchService
import com.github.korurg.jackett.domain.SearchFilters
import com.github.korurg.shared.media.MediaType
import com.github.korurg.tmdb.ReleaseQuery
import com.github.korurg.tmdb.TmdbService
import com.github.korurg.tmdb.domain.TmdbTitleDetails
import com.github.korurg.tmdb.domain.TmdbUnreachableException
import com.github.korurg.torrserver.TorrentAddService
import com.github.korurg.torrserver.api.response.TorrentFile
import com.github.korurg.torrserver.api.response.isVideo
import com.github.korurg.torrserver.api.response.pickVideo
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.audio.domain.AudioOption
import com.github.korurg.ui.audio.AudioPickerDialogHost
import com.github.korurg.ui.audio.rememberAudioPicker
import com.github.korurg.torrserver.client.TorrServerClient
import com.github.korurg.ui.LanguageState
import com.github.korurg.vlc.PlaybackService
import com.github.korurg.vlc.domain.PlaybackRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/**
 * Loads a title card and renders it.
 *
 * The loading itself is the place where "TMDB is optional" is implemented: details are
 * fetched when the integration is available and the card does not depend on them. The
 * same flow runs for a TMDB suggestion and for a Jackett result, only the entry point
 * differs — which is why there is one screen instead of two.
 */
@Composable
fun TitlePageHost(
    state: TitlePageState,
    onBack: () -> Unit,
    titleService: TitleService = koinInject(),
    tmdbService: TmdbService = koinInject(),
    searchService: SearchService = koinInject(),
    addService: TorrentAddService = koinInject(),
    playService: PlaybackService = koinInject(),
    torrServer: TorrServerClient = koinInject(),
    languageState: LanguageState = koinInject(),
    audioService: AudioService = koinInject(),
    watchProgress: WatchProgressRepository = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val audioPicker = rememberAudioPicker()
    var currentAudioResult: com.github.korurg.jackett.domain.SearchResult? by remember { mutableStateOf(null) }
    val target = state.target ?: return

    // Details are a bonus: a failure leaves the card assembled from the target alone.
    //
    // A card opened from a resume note carries no TMDB id, but its torrent is linked
    // to a title row that already has one — that id is what makes the poster and the
    // episode catalog appear, exactly as the poster did on the home rail.
    LaunchedEffect(target) {
        state.detailsLoading = false
        state.detailsError = null
        state.details = null
        if (!tmdbService.available) return@LaunchedEffect

        val resolved = when (target) {
            is TitleTarget.Tmdb -> target
            is TitleTarget.Release, is TitleTarget.Resume -> {
                val tmdbId = runCatching { titleService.tmdbTargetOf(target) }.getOrNull()
                if (tmdbId == null) {
                    state.detailsLoading = false
                    return@LaunchedEffect
                }
                tmdbId
            }
        }
        state.detailsLoading = true
        try {
            state.details = tmdbService.details(resolved.type, resolved.id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: TmdbUnreachableException) {
            state.detailsError = "tmdbUnreachable"
        } catch (_: Exception) {
            state.detailsError = "tmdbDetailsFailed"
        } finally {
            state.detailsLoading = false
        }
    }

    // The stored title: created on open, so the series block and the releases have an
    // owner even before the first Watch, and the release-born path has a row to grow on.
    LaunchedEffect(target, state.details) {
        val details = state.details
        val stored = runCatching { titleService.ensureTitle(target, details) }.getOrNull()
        state.storedTitleId = stored?.id
        // The resume note's own media type is a guess from the file name; the stored
        // title knows better once the release is linked to a series.
        val card = TitleCardBuilder.build(target, details)
        state.card = card
        if (stored != null && details != null && titleService.isReleaseBorn(stored)) {
            titleService.attachMetadata(stored, details)
        }
        if (stored != null) {
            // Torrents of the title: the block under the hero names the copy the
            // library already holds, so the user does not add a second one by accident.
            state.torrents = titleService.torrentsOf(stored.id)
            // Episode names come from the catalog and are stored before the block is
            // assembled, so a second open shows them without a network round trip.
            titleService.fillEpisodeNames(stored.id, details)
            val files = filesOf(stored.id, titleService, torrServer)
            state.episodes = titleService.episodesOf(stored.id, details, files, card.resumeFile)
            // The season the user stopped in is the one the list opens on: opening a
            // series on season 1 would hide the very episode the hero resumes.
            state.selectedSeason = state.episodes.continueWatching?.ref?.season
                ?: card.resumeFile?.season
                ?: state.episodes.seasons.firstOrNull()?.season
        }
    }

    val releaseQuery = remember(state.details, target) {
        val details = state.details
        if (details != null) ReleaseQuery(details.title, details.releaseYear)
        else when (target) {
            is TitleTarget.Tmdb -> ReleaseQuery(target.title, target.releaseYear)
            is TitleTarget.Release -> ReleaseQuery(target.name, target.year)
            is TitleTarget.Resume -> ReleaseQuery(target.name, target.year)
        }
    }

    LaunchedEffect(
        releaseQuery.text,
        state.category,
        state.voice,
        state.quality,
        state.season,
        state.sort,
        state.descending,
        state.refreshGeneration,
    ) {
        state.releasesLoading = true
        state.releasesError = null
        try {
            state.response = searchService.search(
                query = releaseQuery.text,
                filters = SearchFilters(state.category, state.voice, state.quality, state.season),
                sort = state.sort,
                descending = state.descending,
                refresh = state.refreshGeneration > 0,
            )
            state.searched = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: JackettNotConfiguredException) {
            state.releasesError = "searchConfigureJackett"
        } catch (_: Exception) {
            state.releasesError = "searchFailed"
        } finally {
            state.releasesLoading = false
        }
    }

    val playbackNotice by playService.notices.collectAsState()
    LaunchedEffect(playbackNotice) {
        playbackNotice?.let {
            state.notice = it
            playService.consumeNotice()
        }
    }

    val card = state.card ?: return

    // The file id is a sorted position and moves with the list, so it is resolved
    // once the torrent is loaded and kept for the hero's resume button.
    LaunchedEffect(card.resumeFile) {
        val resume = card.resumeFile ?: return@LaunchedEffect
        state.resumeFileIndex = runCatching {
            torrServer.status(resume.torrentHash)?.allFiles
                ?.firstOrNull { it.path == resume.filePath }?.id
        }.getOrNull() ?: 0
    }

    /** Plays one episode: the mapped file of the torrent it belongs to. */
    fun playEpisode(row: EpisodeRow) {
        val hash = row.torrentHash ?: return
        val path = row.filePath ?: return
        // The mapping is the authority on the file; the index is only a hint, but it
        // saves a status round trip when it is known.
        scope.launch {
            val file = if (row.fileIndex > 0) TorrentFile(row.fileIndex, path) else {
                runCatching { torrServer.status(hash)?.files?.firstOrNull { it.path == path } }.getOrNull()
                    ?: TorrentFile(0, path)
            }
            playService.play(
                PlaybackRequest(
                    torrentHash = hash,
                    filePath = path,
                    fileIndex = file.id,
                    fallbackFile = file,
                    titleId = state.storedTitleId,
                )
            )
        }
    }

    TitleDetailsPage(
        card = card,
        episodes = state.episodes,
        selectedSeason = state.selectedSeason,
        onSeasonSelected = { state.selectedSeason = it },
        onPlayEpisode = ::playEpisode,
        torrents = state.torrents,
        currentTorrentHash = card.resumeFile?.torrentHash,
        releaseQuery = releaseQuery,
        response = state.response,
        loading = state.releasesLoading,
        error = state.releasesError,
        notice = state.notice,
        onNoticeDismiss = { state.notice = null },
        facts = card.facts(languageState.language),
        people = card.cast.map { PersonRow(it.name, it.role) } +
            card.directors.map { PersonRow(it, null) },
        category = state.category,
        voice = state.voice,
        quality = state.quality,
        season = state.season,
        sort = state.sort,
        descending = state.descending,
        onCategory = { state.category = it },
        onVoice = { state.voice = it },
        onQuality = { state.quality = it },
        onSeason = { state.season = it },
        onSort = {
            if (state.sort == it) state.descending = !state.descending else {
                state.sort = it
                state.descending = it.defaultDescending
            }
        },
        onResumeFile = {
            val resume = card.resumeFile ?: return@TitleDetailsPage
            playService.play(
                PlaybackRequest(
                    torrentHash = resume.torrentHash,
                    filePath = resume.filePath,
                    fileIndex = state.resumeFileIndex,
                    fallbackFile = TorrentFile(state.resumeFileIndex, resume.filePath),
                    titleId = state.storedTitleId,
                )
            )
        },
        onWatch = { result ->
            currentAudioResult = result
            scope.launch {
                watchRelease(
                    result = result,
                    storedTitleId = state.storedTitleId,
                    titleService = titleService,
                    addService = addService,
                    playService = playService,
                    audioService = audioService,
                    watchProgress = watchProgress,
                    onNotice = { state.notice = it },
                    // A series continues at its next episode: the release may be a whole
                    // season pack, and its largest file is not where watching starts.
                    continued = state.episodes.continueWatching?.ref,
                    pickAudio = { options -> audioPicker.pick(options) },
                )
                // The release just watched is now part of the title: reload so the
                // list, the torrent block and the episode block include it without
                // reopening the card.
                val files = state.storedTitleId?.let { filesOf(it, titleService, torrServer) }.orEmpty()
                state.storedTitleId?.let {
                    state.episodes = titleService.episodesOf(it, state.details, files)
                    state.torrents = titleService.torrentsOf(it)
                }
            }
        },
        onBack = {
            state.reset()
            onBack()
        },
        onRefresh = { state.refreshGeneration++ },
    )

    AudioPickerDialogHost(
        picker = audioPicker,
        onRatingChange = { option, rating ->
            withContext(Dispatchers.IO) {
                option.studioId?.let { runCatching { audioService.setRating(it, rating) }.getOrNull() }
                    ?: audioService.ensureStudio(option.matchedName)
                        ?.let { runCatching { audioService.setRating(it.id, rating) }.getOrNull() }
                val result = currentAudioResult ?: return@withContext emptyList()
                runCatching { audioService.optionsFor(result) }.getOrDefault(emptyList())
            }
        },
    )
}

/**
 * Watches a release of the card: joins it to the open title first, then plays.
 *
 * The link is what makes the chosen release and its episode mapping part of the card
 * on the next open, so it is written before the player starts.
 *
 * [continued] is the episode the series starts at. A season pack holds every episode,
 * so the file is picked by that episode instead of by size: without it, Watch on a
 * series pack starts whichever episode happens to be the largest file.
 */
private suspend fun watchRelease(
    result: com.github.korurg.jackett.domain.SearchResult,
    storedTitleId: Long?,
    titleService: TitleService,
    addService: TorrentAddService,
    playService: PlaybackService,
    audioService: AudioService,
    watchProgress: WatchProgressRepository,
    onNotice: (String) -> Unit,
    continued: com.github.korurg.feature.episodes.domain.EpisodeRef? = null,
    pickAudio: suspend (List<AudioOption>) -> AudioOption?,
) {
    val title = storedTitleId?.let { titleService.titleById(it) }
    when (
        val outcome = addService.addAndResolve(
            result,
            tmdbTitle = null,
            title = title,
            pick = { status, files ->
                val episodeFile = storedTitleId?.let { id ->
                    titleService.startFileOf(id, status.hash, files, continued)
                }
                episodeFile ?: files.pickVideo()
            },
        )
    ) {
        is com.github.korurg.torrserver.domain.AddTorrentResult.Ready -> {
            fun play(studioId: Long?, trackIndex: Int?) {
                playService.play(
                    PlaybackRequest(
                        torrentHash = outcome.status.hash,
                        filePath = outcome.video.path,
                        fileIndex = outcome.video.id,
                        fallbackFile = outcome.video,
                        titleId = storedTitleId,
                        audioStudioId = studioId,
                        audioTrackIndex = trackIndex,
                    )
                )
            }
            suspend fun playPicked(option: AudioOption?) {
                if (option == null) {
                    play(null, null)
                    return
                }
                val studio = withContext(Dispatchers.IO) {
                    runCatching { audioService.ensureStudio(option.matchedName) }.getOrNull()
                }
                play(studio?.id ?: option.studioId, option.audioTrackIndex)
            }
            // Remembered for this file first, then for the title, then a fresh
            // choice — and only a real set of options becomes a question.
            val remembered = withContext(Dispatchers.IO) {
                runCatching { watchProgress.find(outcome.status.hash, outcome.video.path) }.getOrNull()
            }
            val preferred = if (remembered?.audioStudioId == null && storedTitleId != null) {
                withContext(Dispatchers.IO) {
                    runCatching { audioService.preferredForTitle(storedTitleId) }.getOrNull()
                }
            } else null
            when {
                remembered?.audioStudioId != null -> play(remembered.audioStudioId, remembered.audioTrackIndex)
                preferred != null -> play(preferred.id, null)
                else -> {
                    val options = withContext(Dispatchers.IO) {
                        runCatching { audioService.optionsFor(result) }.getOrDefault(emptyList())
                    }
                    when {
                        options.isEmpty() -> play(null, null)
                        options.size == 1 -> playPicked(options.single())
                        else -> playPicked(pickAudio(options))
                    }
                }
            }
        }

        is com.github.korurg.torrserver.domain.AddTorrentResult.NoVideo -> onNotice("torrentAddedNoVideo")
        is com.github.korurg.torrserver.domain.AddTorrentResult.Failed -> onNotice(outcome.messageKey)
    }
}

/**
 * Files TorrServer holds for the title's torrents, keyed by hash.
 *
 * Only the video files are kept: the mapping is about what can be played, and a series
 * pack is mostly subtitles and samples. A torrent that is not in the server yet simply
 * has no entry, which reads as "not downloaded".
 */
private suspend fun filesOf(
    titleId: Long,
    service: TitleService,
    client: TorrServerClient,
): Map<String, List<TorrentFile>> {
    val hashes = service.hashesOf(titleId)
    if (hashes.isEmpty()) return emptyMap()
    val result = mutableMapOf<String, List<TorrentFile>>()
    hashes.forEach { hash ->
        val files = runCatching { client.status(hash)?.files }.getOrNull().orEmpty()
        // The parser needs the whole list, including samples: skipping a small video
        // is what leaves an episode without a file.
        if (files.isNotEmpty()) result[hash] = files
    }
    return result
}
