package com.github.korurg.unit.feature.playback

import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.AudioStudioRecord
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.playback.PlaybackAudioService
import com.github.korurg.feature.playback.client.AudioStartupTarget
import com.github.korurg.feature.playback.client.PlaybackSession
import com.github.korurg.feature.playback.domain.PlaybackChoice
import com.github.korurg.feature.playback.domain.PreferredAudio
import com.github.korurg.feature.playback.domain.VlcAudioStream
import com.github.korurg.feature.playback.domain.VlcLaunch
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.torrent.TorrentFile
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Preferences and the post-start audio prompt of a playback session. */
class PlaybackAudioServiceTest {

    private val dispatcher = testUnconfinedDispatcher()

    private fun stream(index: Int, title: String) = VlcAudioStream(
        streamIndex = index,
        title = title,
        language = "Russian",
        codec = "aac",
        decoded = index == 1,
    )

    private class FakeAudio {
        var titleStudio: Long? = null
        var seasonStudio: Long? = null
        var rememberedStudio: Long? = 55
        var rating: Int = 3
        var onRate: () -> Unit = {}
        val streamStudios = mutableMapOf<String, Long?>()
        val seasonSaved = mutableListOf<Triple<Long, Int, Long>>()
        val titleSaved = mutableListOf<Pair<Long, Long>>()
        val rateCalls = mutableListOf<Pair<AudioOption, Int>>()

        private fun studio(id: Long?): AudioStudioRecord? =
            id?.let { AudioStudioRecord(it, "studio-$it", rating, 0, 0) }

        val service: AudioService = mock {
            on { preferredForTitle(any()) } doAnswer { studio(titleStudio) }
            on { preferredForSeason(any(), any()) } doAnswer { studio(seasonStudio) }
            on { findStudioForTitle(anyOrNull()) } doAnswer { invocation ->
                studio(invocation.getArgument<String?>(0)?.let { streamStudios[it] })
            }
            on { rememberStreamTitle(anyOrNull()) } doAnswer { studio(rememberedStudio) }
            on { rememberTitleChoice(any(), any()) } doAnswer { invocation ->
                titleSaved += invocation.getArgument<Long>(0) to invocation.getArgument<Long>(1)
                Unit
            }
            on { rememberSeasonChoice(any(), any(), any()) } doAnswer { invocation ->
                seasonSaved += Triple(
                    invocation.getArgument(0),
                    invocation.getArgument(1),
                    invocation.getArgument(2),
                )
                Unit
            }
            on { optionForName(anyOrNull(), anyOrNull()) } doAnswer { invocation ->
                val name = invocation.getArgument<String?>(0)
                val index = invocation.getArgument<Int?>(1) ?: 0
                name?.let {
                    AudioOption(
                        studioId = streamStudios[it],
                        displayName = it,
                        rating = rating,
                        audioTrackIndex = index,
                        matchedName = it,
                    )
                }
            }
            on { rate(any(), any()) } doAnswer { invocation ->
                val option = invocation.getArgument<AudioOption>(0)
                val newRating = invocation.getArgument<Int>(1)
                rateCalls += option to newRating
                rating = newRating
                onRate()
                null
            }
        }
    }

    private fun service(
        progress: WatchProgressRepository,
        port: FakeAudio,
        switches: MutableList<Int>? = null,
    ): PlaybackAudioService = PlaybackAudioService(
        progress = progress,
        audio = port.service,
        ioDispatcher = dispatcher,
        scope = CoroutineScope(SupervisorJob() + dispatcher),
        switchTrack = { _, streamIndex ->
            switches?.add(streamIndex)
            true
        },
    )

    private fun progressRecord(studioId: Long, track: Int) = WatchProgressRecord(
        torrentHash = "abc",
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

    private fun choice(stream: VlcAudioStream, streams: List<VlcAudioStream>, rememberForSeason: Boolean = false) =
        PlaybackChoice(
            hash = "abc",
            filePath = "S01E01.mkv",
            fileIndex = 1,
            titleId = 7,
            seasonNumber = 2,
            rememberForSeason = rememberForSeason,
            stream = stream,
            audioStreams = streams,
        )

    private fun runnableSession(streams: List<VlcAudioStream>): PlaybackSession = mock<PlaybackSession> {
        on { audioStreams } doReturn streams
        on { isRunning } doReturn true
    }

    @Test
    fun `preferred audio checks the explicit choice, then the file, then season, then title`() = runBlocking {
        val port = FakeAudio().apply {
            titleStudio = 22
            seasonStudio = 33
        }
        val service = service(mock(), port)
        val request = PlaybackRequest(torrentHash = "abc", filePath = "f.mkv", seasonNumber = 2)

        assertEquals(
            PreferredAudio(44, 1),
            service.preferredAudio(request.copy(audioStudioId = 44, audioTrackIndex = 1), null, titleId = 7),
        )
        assertEquals(
            PreferredAudio(11, 2),
            service.preferredAudio(request, progressRecord(11, 2), titleId = 7),
        )
        assertEquals(PreferredAudio(33, null), service.preferredAudio(request, null, titleId = 7))

        port.seasonStudio = null
        assertEquals(PreferredAudio(22, null), service.preferredAudio(request, null, titleId = 7))
    }

    @Test
    fun `persist choice writes the season only when asked`() = runBlocking {
        val progress = mock<WatchProgressRepository>()
        val port = FakeAudio()
        val service = service(progress, port)
        val streams = listOf(stream(1, "LostFilm"), stream(2, "Yakuza"))
        val picked = streams.first()

        service.persistChoice(choice(picked, streams, rememberForSeason = false))
        assertTrue(port.seasonSaved.isEmpty())
        assertEquals(listOf(7L to 55L), port.titleSaved)

        service.persistChoice(choice(picked, streams, rememberForSeason = true))
        assertEquals(listOf(Triple(7L, 2, 55L)), port.seasonSaved)
        verify(progress, times(2))
            .saveAudioChoice(any(), any(), any(), any(), anyOrNull())
    }

    @Test
    fun `a remembered studio present among the tracks skips the dialog and keeps the held choice`() = runBlocking {
        val progress = mock<WatchProgressRepository>()
        val port = FakeAudio().apply {
            streamStudios["LostFilm"] = 55
            streamStudios["Yakuza"] = 66
        }
        val service = service(progress, port)
        val streams = listOf(stream(1, "LostFilm"), stream(2, "Yakuza"))
        val request = PlaybackRequest(torrentHash = "abc", filePath = "S01E01.mkv", seasonNumber = 2)
        val target = AudioStartupTarget(
            running = runnableSession(streams),
            launch = VlcLaunch(listOf("vlc"), 8080, "pw"),
            request = request,
            file = TorrentFile(1, "S01E01.mkv"),
            titleId = 7,
            preferred = PreferredAudio(55, 0),
        )

        service.beginStartup()
        service.persistChoice(choice(streams.first(), streams))
        verify(progress, never()).saveAudioChoice(any(), any(), any(), any(), anyOrNull())

        service.handleStartup(target)

        assertNull(service.pendingAudio.value)
        verify(progress).saveAudioChoice("abc", "S01E01.mkv", 1, 55L, 0)
    }

    @Test
    fun `a remembered studio without a known track switches and saves it`() = runBlocking {
        val progress = mock<WatchProgressRepository>()
        val port = FakeAudio().apply {
            streamStudios["LostFilm"] = 55
            streamStudios["Yakuza"] = 66
        }
        val switches = mutableListOf<Int>()
        val service = service(progress, port, switches)
        val streams = listOf(stream(1, "LostFilm"), stream(2, "Yakuza"))
        val target = AudioStartupTarget(
            running = runnableSession(streams),
            launch = VlcLaunch(listOf("vlc"), 8080, "pw"),
            request = PlaybackRequest(torrentHash = "abc", filePath = "S01E01.mkv", seasonNumber = 2),
            file = TorrentFile(1, "S01E01.mkv"),
            titleId = 7,
            preferred = PreferredAudio(55, null),
        )

        service.beginStartup()
        service.handleStartup(target)

        assertEquals(listOf(1), switches)
        verify(progress).saveAudioChoice("abc", "S01E01.mkv", 1, 55L, 0)
    }

    @Test
    fun `a missing remembered studio opens the dialog and cancelling changes nothing`() = runBlocking {
        val progress = mock<WatchProgressRepository>()
        val port = FakeAudio().apply {
            streamStudios["LostFilm"] = 55
            streamStudios["Yakuza"] = 66
        }
        val switches = mutableListOf<Int>()
        val service = service(progress, port, switches)
        val streams = listOf(stream(1, "LostFilm"), stream(2, "Yakuza"))
        val request = PlaybackRequest(torrentHash = "abc", filePath = "S01E01.mkv", seasonNumber = 2)
        val target = AudioStartupTarget(
            running = runnableSession(streams),
            launch = VlcLaunch(listOf("vlc"), 8080, "pw"),
            request = request,
            file = TorrentFile(1, "S01E01.mkv"),
            titleId = 7,
            preferred = PreferredAudio(99, null),
        )

        service.beginStartup()
        service.persistChoice(choice(streams.first(), streams))
        val job = async(dispatcher) { service.handleStartup(target) }
        val shown = withTimeout(5_000) { service.pendingAudio.filterNotNull().first() }

        assertEquals(listOf("LostFilm", "Yakuza"), shown.options.map { it.displayName })
        assertEquals(true, shown.canRememberForSeason)
        service.onPendingDismissed()
        job.await()

        assertNull(service.pendingAudio.value)
        assertTrue(switches.isEmpty())
        verify(progress, never()).saveAudioChoice(any(), any(), any(), any(), anyOrNull())
    }

    @Test
    fun `picking a real track switches it, saves the file and remembers the season`() = runBlocking {
        val progress = mock<WatchProgressRepository>()
        val port = FakeAudio().apply {
            streamStudios["LostFilm"] = 55
            streamStudios["Yakuza"] = 66
        }
        val switches = mutableListOf<Int>()
        val service = service(progress, port, switches)
        val streams = listOf(stream(1, "LostFilm"), stream(2, "Yakuza"))
        val request = PlaybackRequest(torrentHash = "abc", filePath = "S01E01.mkv", seasonNumber = 2)
        val target = AudioStartupTarget(
            running = runnableSession(streams),
            launch = VlcLaunch(listOf("vlc"), 8080, "pw"),
            request = request,
            file = TorrentFile(1, "S01E01.mkv"),
            titleId = 7,
            preferred = PreferredAudio(null, null),
        )

        service.beginStartup()
        val job = async(dispatcher) { service.handleStartup(target) }
        val shown = withTimeout(5_000) { service.pendingAudio.filterNotNull().first() }
        val chosen = assertNotNull(shown.options.getOrNull(1))
        service.onPendingPicked(chosen, rememberForSeason = true)
        job.await()

        assertNull(service.pendingAudio.value)
        assertEquals(listOf(2), switches)
        verify(progress).saveAudioChoice("abc", "S01E01.mkv", 1, 55L, 1)
        assertEquals(listOf(7L to 55L), port.titleSaved)
        assertEquals(listOf(Triple(7L, 2, 55L)), port.seasonSaved)
    }

    @Test
    fun `rating in the post-start dialog republishes the real track options`() = runBlocking {
        val progress = mock<WatchProgressRepository>()
        val port = FakeAudio().apply {
            streamStudios["LostFilm"] = 55
            streamStudios["Yakuza"] = 66
            onRate = { rating = 5 }
        }
        val switches = mutableListOf<Int>()
        val service = service(progress, port, switches)
        val streams = listOf(stream(1, "LostFilm"), stream(2, "Yakuza"))
        val target = AudioStartupTarget(
            running = runnableSession(streams),
            launch = VlcLaunch(listOf("vlc"), 8080, "pw"),
            request = PlaybackRequest(torrentHash = "abc", filePath = "S01E01.mkv"),
            file = TorrentFile(1, "S01E01.mkv"),
            titleId = null,
            preferred = PreferredAudio(null, null),
        )

        service.beginStartup()
        val job = async(dispatcher) { service.handleStartup(target) }
        val shown = withTimeout(5_000) { service.pendingAudio.filterNotNull().first() }
        assertEquals(3, shown.options.first().rating)

        service.onPendingRatingChanged(shown.options.first(), 5)
        val rated = withTimeout(5_000) {
            service.pendingAudio.filterNotNull()
                .filter { request -> request.options.all { it.rating == 5 } }
                .first()
        }
        assertEquals(false, rated.canRememberForSeason)
        assertEquals(listOf(shown.options.first() to 5), port.rateCalls)

        service.onPendingPicked(rated.options.first(), rememberForSeason = true)
        job.await()

        assertNull(service.pendingAudio.value)
        assertEquals(listOf(1), switches)
        assertTrue(port.seasonSaved.isEmpty())
        verify(progress).saveAudioChoice("abc", "S01E01.mkv", 1, 55L, 0)
    }
}
