package com.github.korurg.unit.feature.library

import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.AudioStudioRecord
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.episodes.EpisodeCatalogService
import com.github.korurg.feature.library.LibraryService
import com.github.korurg.feature.library.WatchReleaseService
import com.github.korurg.feature.library.domain.EpisodeFilePlayback
import com.github.korurg.feature.library.domain.LibraryFailure
import com.github.korurg.feature.library.domain.LibraryResult
import com.github.korurg.feature.library.domain.WatchOutcome
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.torrserver.domain.TorrentSnapshot
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioChoiceResult
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.torrent.TorrentFile
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.runBlocking
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Season-aware dubbing decision and storage in the watch pipeline. */
class WatchReleaseServiceTest {

    private fun result() = SearchResult(
        title = "Show",
        size = 1000,
        quality = VideoQuality.P1080,
        categories = listOf("5000"),
        audio = emptyList(),
        seasons = listOf(2),
        seeders = 1,
        peers = 1,
        episodeCount = 1,
        avgEpisodeSeconds = null,
        totalSeconds = null,
    )

    private fun option(name: String, id: Long?, track: Int? = null) = AudioOption(
        studioId = id,
        displayName = name,
        rating = 3,
        audioTrackIndex = track,
        matchedName = name,
    )

    private fun progressRecord(studioId: Long?, track: Int?) = WatchProgressRecord(
        torrentHash = "hash",
        filePath = "S01E01.mkv",
        fileIndex = 1,
        positionSeconds = 0,
        durationSeconds = 0,
        finished = false,
        watchCount = 1,
        firstWatchedAt = 0,
        lastWatchedAt = 0,
        episodeId = null,
        audioStudioId = studioId,
        audioTrackIndex = track,
    )

    private fun studio(id: Long?): AudioStudioRecord? = id?.let { AudioStudioRecord(it, "studio-$it", 3, 0, 0) }

    private class RecordingAudio(
        var titleStudio: Long? = null,
        var seasonStudio: Long? = null,
        var options: List<AudioOption> = emptyList(),
        var ensuredStudio: Long? = null,
    ) {
        val seasonAsked = mutableListOf<Pair<Long, Int>>()
        val seasonSaved = mutableListOf<Triple<Long, Int, Long>>()
    }

    private fun audioService(audio: RecordingAudio): AudioService = mock {
        on { optionsFor(any()) } doReturn audio.options
        on { preferredForTitle(any()) } doReturn studio(audio.titleStudio)
        on { preferredForSeason(any(), any()) } doAnswer { invocation ->
            audio.seasonAsked += invocation.getArgument<Long>(0) to invocation.getArgument<Int>(1)
            studio(audio.seasonStudio)
        }
        on { ensureStudio(any()) } doReturn studio(audio.ensuredStudio)
        on { rememberSeasonChoice(any(), any(), any()) } doAnswer { invocation ->
            audio.seasonSaved += Triple(
                invocation.getArgument(0),
                invocation.getArgument(1),
                invocation.getArgument(2),
            )
            Unit
        }
    }

    private class RecordingEpisodes(var episodeFile: TorrentFile? = null) {
        val exactCalls = mutableListOf<Pair<String, EpisodeRef>>()
    }

    private suspend fun resolvePick(
        pick: suspend (TorrentSnapshot, List<TorrentFile>) -> TorrentFile?,
    ): LibraryResult {
        val snapshot = mock<TorrentSnapshot>()
        whenever(snapshot.hash).thenReturn("hash")
        val file = pick(snapshot, listOf(TorrentFile(1, "Show/S01E02.mkv")))
        return if (file == null) {
            LibraryResult.Failed(LibraryFailure.NO_VIDEO)
        } else {
            LibraryResult.Added("hash", file.path, file.id)
        }
    }

    private fun service(
        audio: RecordingAudio,
        progress: WatchProgressRepository,
        requests: MutableList<PlaybackRequest>,
        episodes: RecordingEpisodes = RecordingEpisodes(),
        pickOutcome: suspend (pick: suspend (TorrentSnapshot, List<TorrentFile>) -> TorrentFile?) -> LibraryResult =
            { LibraryResult.Added("hash", "S01E01.mkv", 1) },
    ): WatchReleaseService {
        val library = mock<LibraryService>()
        val episodesService = mock<EpisodeCatalogService>()
        runBlocking {
            whenever(library.add(any(), anyOrNull(), anyOrNull(), anyOrNull()))
                .doSuspendableAnswer { invocation ->
                    val pick = invocation.getArgument<suspend (TorrentSnapshot, List<TorrentFile>) -> TorrentFile?>(3)
                    pickOutcome(pick)
                }
            whenever(episodesService.startFile(any(), any(), any(), anyOrNull())).thenReturn(null)
            whenever(episodesService.startEpisodeFile(any(), any(), any(), any()))
                .doSuspendableAnswer { invocation ->
                    episodes.exactCalls += invocation.getArgument<String>(1) to invocation.getArgument(3)
                    episodes.episodeFile
                }
        }
        val playback = mock<PlaybackService> {
            on { play(any()) } doAnswer { invocation ->
                requests += invocation.getArgument<PlaybackRequest>(0)
                Unit
            }
        }
        return WatchReleaseService(
            library = library,
            progress = progress,
            episodes = episodesService,
            audio = audioService(audio),
            playback = playback,
            ioDispatcher = testUnconfinedDispatcher(),
        )
    }

    private fun progress(studioId: Long?, track: Int?): WatchProgressRepository {
        val progress = mock<WatchProgressRepository>()
        whenever(progress.find(any(), any())).thenReturn(
            if (studioId == null && track == null) null else progressRecord(studioId, track),
        )
        return progress
    }

    @Test
    fun `a season preference beats the title preference and the options`() = runBlocking {
        val requests = mutableListOf<PlaybackRequest>()
        val audio = RecordingAudio(titleStudio = 22, seasonStudio = 33, options = listOf(option("A", null)))
        val watch = service(audio, progress(null, null), requests)

        watch.watch(result(), titleId = 7, continued = null, pickAudio = { error("picker not used") }, seasonNumber = 2)

        assertEquals(listOf(7L to 2), audio.seasonAsked)
        val request = requests.single()
        assertEquals(33, request.audioStudioId)
        assertNull(request.audioTrackIndex)
        assertEquals(2, request.seasonNumber)
        assertEquals(false, request.rememberForSeason)
    }

    @Test
    fun `the title preference applies when the season has none`() = runBlocking {
        val requests = mutableListOf<PlaybackRequest>()
        val audio = RecordingAudio(titleStudio = 22, options = listOf(option("A", null)))
        val watch = service(audio, progress(null, null), requests)

        watch.watch(result(), titleId = 7, continued = null, pickAudio = { error("picker not used") }, seasonNumber = 2)

        assertEquals(22, requests.single().audioStudioId)
    }

    @Test
    fun `the file's own choice beats the season preference`() = runBlocking {
        val requests = mutableListOf<PlaybackRequest>()
        val audio = RecordingAudio(titleStudio = 22, seasonStudio = 33)
        val watch = service(audio, progress(11, 2), requests)

        watch.watch(result(), titleId = 7, continued = null, pickAudio = { error("picker not used") }, seasonNumber = 2)

        val request = requests.single()
        assertEquals(11, request.audioStudioId)
        assertEquals(2, request.audioTrackIndex)
        assertTrue(audio.seasonAsked.isEmpty())
    }

    @Test
    fun `picking with remember for the season saves the season and passes the flag`() = runBlocking {
        val requests = mutableListOf<PlaybackRequest>()
        val picked = option("LostFilm", null, track = 1)
        val audio = RecordingAudio(
            ensuredStudio = 55,
            options = listOf(picked, option("Yakuza", null)),
        )
        val watch = service(audio, progress(null, null), requests)
        var seen: AudioChoiceRequest? = null

        watch.watch(
            result = result(),
            titleId = 7,
            continued = null,
            pickAudio = { request ->
                seen = request
                AudioChoiceResult(picked, rememberForSeason = true)
            },
            seasonNumber = 2,
        )

        assertEquals(true, seen?.canRememberForSeason)
        assertEquals(2, seen?.options?.size)
        assertEquals(listOf(Triple(7L, 2, 55L)), audio.seasonSaved)
        val request = requests.single()
        assertEquals(55, request.audioStudioId)
        assertEquals(1, request.audioTrackIndex)
        assertEquals(2, request.seasonNumber)
        assertEquals(true, request.rememberForSeason)
    }

    @Test
    fun `a single option starts without a picker and without saving the season`() = runBlocking {
        val requests = mutableListOf<PlaybackRequest>()
        val only = option("LostFilm", null, track = 0)
        val audio = RecordingAudio(ensuredStudio = 55, options = listOf(only))
        val watch = service(audio, progress(null, null), requests)

        watch.watch(result(), titleId = 7, continued = null, pickAudio = { error("picker not used") }, seasonNumber = 2)

        assertTrue(audio.seasonSaved.isEmpty())
        val request = requests.single()
        assertEquals(55, request.audioStudioId)
        assertEquals(0, request.audioTrackIndex)
        assertEquals(false, request.rememberForSeason)
    }

    @Test
    fun `an exact episode launch plays the selected episode file`() = runBlocking {
        val requests = mutableListOf<PlaybackRequest>()
        val audio = RecordingAudio()
        val episodes = RecordingEpisodes(episodeFile = TorrentFile(2, "Show/S01E01.mkv"))
        val watch = service(
            audio,
            progress(null, null),
            requests,
            episodes,
            pickOutcome = { pick -> resolvePick(pick) },
        )
        val episode = EpisodeRef(season = 1, episode = 1)

        val outcome = watch.watchEpisode(
            result = result(),
            titleId = 7,
            episode = episode,
            pickAudio = { error("picker not used") },
            seasonNumber = 1,
        )

        assertEquals(WatchOutcome.Watching, outcome)
        assertEquals(listOf("hash" to episode), episodes.exactCalls)
        val request = requests.single()
        assertEquals("Show/S01E01.mkv", request.filePath)
        assertEquals(2, request.fileIndex)
    }

    @Test
    fun `an exact episode missing from the release fails without playing another episode`() = runBlocking {
        val requests = mutableListOf<PlaybackRequest>()
        val audio = RecordingAudio()
        val episodes = RecordingEpisodes(episodeFile = null)
        val watch = service(
            audio,
            progress(null, null),
            requests,
            episodes,
            pickOutcome = { pick -> resolvePick(pick) },
        )
        val episode = EpisodeRef(season = 1, episode = 4)

        val outcome = watch.watchEpisode(
            result = result(),
            titleId = 7,
            episode = episode,
            pickAudio = { error("picker not used") },
            seasonNumber = 1,
        )

        assertEquals(WatchOutcome.Failed(LibraryFailure.EPISODE_NOT_FOUND), outcome)
        assertEquals(listOf("hash" to episode), episodes.exactCalls)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun `an exact episode without a stored title fails before adding a release`() = runBlocking {
        val requests = mutableListOf<PlaybackRequest>()
        val audio = RecordingAudio()
        val episodes = RecordingEpisodes(episodeFile = TorrentFile(2, "Show/S01E01.mkv"))
        val watch = service(
            audio,
            progress(null, null),
            requests,
            episodes,
            pickOutcome = { pick -> resolvePick(pick) },
        )

        val outcome = watch.watchEpisode(
            result = result(),
            titleId = null,
            episode = EpisodeRef(season = 1, episode = 1),
            pickAudio = { error("picker not used") },
            seasonNumber = 1,
        )

        assertEquals(WatchOutcome.Failed(LibraryFailure.EPISODE_NOT_FOUND), outcome)
        assertTrue(episodes.exactCalls.isEmpty())
        assertTrue(requests.isEmpty())
    }

    @Test
    fun `a title preference absent from known options asks before playing`() = runBlocking {
        val requests = mutableListOf<PlaybackRequest>()
        val audio = RecordingAudio(
            titleStudio = 22,
            options = listOf(option("LostFilm", 11), option("Дубляж", 12)),
        )
        val watch = service(audio, progress(null, null), requests)
        var seen: AudioChoiceRequest? = null

        watch.watch(
            result = result(),
            titleId = 7,
            continued = null,
            pickAudio = { request ->
                seen = request
                AudioChoiceResult(request.options.first { it.studioId == 11L }, rememberForSeason = false)
            },
            seasonNumber = 2,
        )

        assertNotNull(seen)
        assertEquals(2, seen.options.size)
        assertEquals(11L, requests.single().audioStudioId)
    }

    @Test
    fun `a season preference absent from known options asks before playing`() = runBlocking {
        val requests = mutableListOf<PlaybackRequest>()
        val audio = RecordingAudio(
            titleStudio = 22,
            seasonStudio = 33,
            options = listOf(option("LostFilm", 11), option("Дубляж", 12)),
        )
        val watch = service(audio, progress(null, null), requests)
        var seen: AudioChoiceRequest? = null

        watch.watch(
            result = result(),
            titleId = 7,
            continued = null,
            pickAudio = { request ->
                seen = request
                AudioChoiceResult(request.options.first { it.studioId == 12L }, rememberForSeason = false)
            },
            seasonNumber = 2,
        )

        assertNotNull(seen)
        assertEquals(12L, requests.single().audioStudioId)
    }

    @Test
    fun `playing an existing episode picks the dubbing before playback`() = runBlocking {
        val requests = mutableListOf<PlaybackRequest>()
        val audio = RecordingAudio(
            titleStudio = 22,
            options = listOf(option("LostFilm", 11), option("Дубляж", 12)),
        )
        val watch = service(audio, progress(null, null), requests)
        var seen: AudioChoiceRequest? = null

        val outcome = watch.playEpisodeFile(
            playback = EpisodeFilePlayback(
                torrentHash = "hash",
                filePath = "Show/S01E02.mkv",
                fileId = 7,
                result = result(),
                titleId = 7,
                seasonNumber = 2,
                restartFromBeginning = true,
            ),
            pickAudio = { request ->
                seen = request
                AudioChoiceResult(request.options.first { it.studioId == 12L }, rememberForSeason = false)
            },
        )

        assertEquals(WatchOutcome.Watching, outcome)
        assertNotNull(seen)
        val request = requests.single()
        assertEquals("Show/S01E02.mkv", request.filePath)
        assertEquals(7, request.fileIndex)
        assertEquals(2, request.seasonNumber)
        assertEquals(12L, request.audioStudioId)
        assertTrue(request.restartFromBeginning)
    }
}
