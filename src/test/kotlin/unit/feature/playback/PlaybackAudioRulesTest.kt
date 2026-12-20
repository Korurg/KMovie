package com.github.korurg.unit.feature.playback

import com.github.korurg.feature.playback.domain.VlcAudioStream
import com.github.korurg.feature.playback.domain.VlcStatus
import com.github.korurg.feature.playback.domain.nextAudioSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Which stream the session believes is playing.
 *
 * The interface never says; the traces are the launch index and the decoded
 * marks. The user's exact seesawing case: switching in the VLC window once
 * creates a new decoded mark, and a second switch from there cannot be told
 * apart from silence.
 */
class PlaybackAudioRulesTest {

    private fun stream(index: Int, title: String, decoded: Boolean = false) =
        VlcAudioStream(streamIndex = index, title = title, language = "Russian", codec = "aac", decoded = decoded)

    private fun status(vararg streams: VlcAudioStream) =
        VlcStatus(state = "playing", time = 10, length = 100, position = 0.1f, audioStreams = streams.toList())

    @Test
    fun `the first decoded stream is the selection`() {
        val next = nextAudioSelection(
            previousStreams = emptyList(),
            previousSelected = null,
            status = status(stream(1, "LostFilm Demo", decoded = true), stream(2, "Yakuza Demo")),
        )

        assertEquals(1, next?.streamIndex)
    }

    @Test
    fun `the launch index confirms the starting stream`() {
        val next = nextAudioSelection(
            previousStreams = emptyList(),
            previousSelected = null,
            status = status(stream(1, "LostFilm Demo", decoded = true), stream(2, "Yakuza Demo")),
            initialAudioTrackIndex = 0,
        )

        assertEquals("LostFilm Demo", next?.title)
    }

    @Test
    fun `a newly decoded stream is the switch`() {
        val previous = status(stream(1, "LostFilm Demo", decoded = true), stream(2, "Yakuza Demo"))
        val selected = nextAudioSelection(emptyList(), null, previous)

        val after = nextAudioSelection(
            previousStreams = previous.audioStreams,
            previousSelected = selected,
            status = status(stream(1, "LostFilm Demo", decoded = true), stream(2, "Yakuza Demo", decoded = true)),
        )

        assertEquals(2, after?.streamIndex)
    }

    @Test
    fun `silence keeps the selection`() {
        val selected = stream(1, "LostFilm Demo", decoded = true)
        val still = status(stream(1, "LostFilm Demo", decoded = true), stream(2, "Yakuza Demo"))

        assertEquals(
            selected.streamIndex,
            nextAudioSelection(listOf(selected), selected, still)?.streamIndex,
        )
    }

    @Test
    fun `two streams decoding at once leave the selection undecided`() {
        val next = nextAudioSelection(
            previousStreams = emptyList(),
            previousSelected = null,
            status = status(stream(1, "LostFilm Demo", decoded = true), stream(2, "Yakuza Demo", decoded = true)),
        )

        assertNull(next)
    }

    @Test
    fun `no stream list keeps whatever was known`() {
        val selected = stream(1, "LostFilm Demo", decoded = true)

        assertEquals(selected, nextAudioSelection(listOf(selected), selected, status()))
    }
}
