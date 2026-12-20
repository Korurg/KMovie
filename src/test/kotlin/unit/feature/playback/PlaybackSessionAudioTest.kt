package com.github.korurg.unit.feature.playback

import com.github.korurg.feature.playback.client.PlaybackSession
import com.github.korurg.feature.playback.client.VlcCommandBuilder
import com.github.korurg.feature.playback.domain.PlaybackSessionOptions
import com.github.korurg.feature.playback.domain.Playhead
import com.github.korurg.feature.playback.domain.VlcAudioStream
import com.github.korurg.feature.playback.domain.VlcStatus
import com.github.korurg.unit.shared.coroutines.testDefaultDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The selection is handed to storage as it happens and survives cancellation —
 * the same contract the playhead has, so closing the application keeps both.
 */
class PlaybackSessionAudioTest {

    private val dispatcher = testDefaultDispatcher()

    private val launch = VlcCommandBuilder(portProvider = { 1 }, passwordProvider = { "pw" })
        .build("sh", "http://example/stream")

    private fun stream(index: Int, title: String, decoded: Boolean = false) =
        VlcAudioStream(streamIndex = index, title = title, language = "Russian", codec = "aac", decoded = decoded)

    private fun statuses() = sequenceOf(
        listOf(stream(1, "LostFilm Demo", decoded = true), stream(2, "Yakuza Demo")),
        listOf(stream(1, "LostFilm Demo", decoded = true), stream(2, "Yakuza Demo", decoded = true)),
    )

    @Test
    fun `starting and switching hands both selections to storage`() = runBlocking {
        val process = ProcessBuilder("sleep", "30").start()
        try {
            val recorded = CopyOnWriteArrayList<VlcAudioStream>()
            var reads = 0
            val session = PlaybackSession(
                launch = launch,
                process = process,
                initial = Playhead(0, 0, false),
                storage = {},
                statusOf = {
                    val streams = statuses().toList().getOrElse(reads++) { emptyList() }
                    VlcStatus("playing", 10 + reads * 10, 100, 0f, streams)
                },
                options = PlaybackSessionOptions(
                    pollIntervalMs = 10,
                    persistEveryMs = 10,
                    audioStorage = { recorded += it!! },
                ),
            )
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val track = scope.launch { session.track(scope) }
            try {
                delay(300)
            } finally {
                scope.cancel()
            }
            track.join()

            assertEquals(listOf(1, 2), recorded.map { it.streamIndex })
            assertEquals(2, session.selectedAudio?.streamIndex)
        } finally {
            sessionStop(process)
        }
    }

    @Test
    fun `a session that never decodes hands nothing`() = runBlocking {
        val process = ProcessBuilder("sleep", "30").start()
        try {
            val recorded = CopyOnWriteArrayList<VlcAudioStream>()
            val session = PlaybackSession(
                launch = launch,
                process = process,
                initial = Playhead(0, 0, false),
                storage = {},
                statusOf = { VlcStatus("playing", 10, 100, 0f, listOf(stream(1, "LostFilm Demo"))) },
                options = PlaybackSessionOptions(
                    pollIntervalMs = 10,
                    persistEveryMs = 10,
                    audioStorage = { recorded += it!! },
                ),
            )
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val track = scope.launch { session.track(scope) }
            try {
                delay(200)
            } finally {
                scope.cancel()
            }
            track.join()

            assertEquals(emptyList(), recorded)
        } finally {
            sessionStop(process)
        }
    }

    private fun sessionStop(process: Process) {
        if (process.isAlive) process.destroy()
    }
}
