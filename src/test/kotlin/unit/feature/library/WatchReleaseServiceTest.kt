package com.github.korurg.unit.feature.library

import com.github.korurg.database.TitleRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.feature.library.LibraryService
import com.github.korurg.feature.library.WatchReleaseService
import com.github.korurg.feature.library.domain.LibraryAudioPort
import com.github.korurg.feature.library.domain.LibraryEpisodeFilePort
import com.github.korurg.feature.library.domain.LibraryPlaybackPort
import com.github.korurg.feature.library.domain.LibraryResult
import com.github.korurg.feature.library.domain.WatchReleasePorts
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
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import kotlin.test.Test
import kotlin.test.assertEquals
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

    private class RecordingAudio(
        var titleStudio: Long? = null,
        var seasonStudio: Long? = null,
        var options: List<AudioOption> = emptyList(),
        var ensuredStudio: Long? = null,
    ) : LibraryAudioPort {
        val seasonAsked = mutableListOf<Pair<Long, Int>>()
        val seasonSaved = mutableListOf<Triple<Long, Int, Long>>()

        override suspend fun optionsFor(result: SearchResult): List<AudioOption> = options

        override suspend fun preferredStudioForTitle(titleId: Long): Long? = titleStudio

        override suspend fun preferredStudioForSeason(titleId: Long, seasonNumber: Int): Long? {
            seasonAsked += titleId to seasonNumber
            return seasonStudio
        }

        override suspend fun ensureStudio(name: String): Long? = ensuredStudio

        override suspend fun rememberSeasonChoice(titleId: Long, seasonNumber: Int, studioId: Long) {
            seasonSaved += Triple(titleId, seasonNumber, studioId)
        }
    }

    private fun service(
        audio: RecordingAudio,
        progress: WatchProgressRepository,
        requests: MutableList<PlaybackRequest>,
    ): WatchReleaseService {
        val library = mock<LibraryService>()
        runBlocking {
            whenever(library.add(any(), anyOrNull(), anyOrNull(), anyOrNull()))
                .thenReturn(LibraryResult.Added("hash", "S01E01.mkv", 1))
        }
        val titles = mock<TitleRepository>()
        val ports = WatchReleasePorts(
            episodes = object : LibraryEpisodeFilePort {
                override suspend fun startFile(
                    titleId: Long,
                    torrentHash: String,
                    files: List<TorrentFile>,
                    continued: EpisodeRef?,
                ) = null
            },
            audio = audio,
            player = object : LibraryPlaybackPort {
                override fun play(request: PlaybackRequest) {
                    requests += request
                }
            },
        )
        return WatchReleaseService(library, titles, progress, ports, testUnconfinedDispatcher())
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
}
