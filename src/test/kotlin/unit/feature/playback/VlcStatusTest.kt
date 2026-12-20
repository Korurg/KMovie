package com.github.korurg.unit.feature.playback

import com.github.korurg.feature.playback.domain.isWatchedToEnd
import com.github.korurg.feature.playback.domain.parseVlcStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VlcStatusTest {

    private fun status(state: String, time: Int, length: Int, position: Float) =
        """<?xml version="1.0" encoding="utf-8"?>
           <root>
             <state>$state</state>
             <time>$time</time>
             <length>$length</length>
             <position>$position</position>
           </root>"""

    @Test
    fun `playing status reports the playhead in seconds`() {
        val parsed = parseVlcStatus(status("playing", time = 754, length = 888, position = 0.849f))

        assertEquals("playing", parsed.state)
        assertEquals(754, parsed.resumeSeconds)
        assertTrue(parsed.isPlaying)
        assertFalse(isWatchedToEnd(parsed.resumeSeconds, parsed.length))
    }

    @Test
    fun `stopped vlc resets time but the duration survives`() {
        val parsed = parseVlcStatus(status("stopped", time = 0, length = 888, position = 0f))

        assertTrue(parsed.isStopped)
        // time = 0 is why the tracker keeps the maximum it ever saw instead.
        assertEquals(0, parsed.resumeSeconds)
        assertEquals(888, parsed.length)
    }

    @Test
    fun `missing length falls back to the position fraction`() {
        val parsed = parseVlcStatus(status("playing", time = 0, length = 0, position = 0.5f))

        assertEquals(0, parsed.resumeSeconds)
        assertEquals(0, parsed.length)
    }

    @Test
    fun `a long container with a lost time is rebuilt from the fraction`() {
        val parsed = parseVlcStatus(status("playing", time = 0, length = 600, position = 0.5f))

        assertEquals(300, parsed.resumeSeconds)
    }

    @Test
    fun `the last share of the file counts as finished`() {
        assertTrue(isWatchedToEnd(887, 888))
        assertFalse(isWatchedToEnd(800, 888))
        // The same share whatever the length: an episode is not judged by a film's
        // margin of a few seconds.
        assertTrue(isWatchedToEnd(1_140, 1_200))
        assertFalse(isWatchedToEnd(1_080, 1_200))
    }

    @Test
    fun `an idle document without tags does not fail`() {
        val parsed = parseVlcStatus("<root><state>stopped</state></root>")

        assertEquals("stopped", parsed.state)
        assertEquals(0, parsed.time)
        assertEquals(0, parsed.length)
        assertFalse(isWatchedToEnd(parsed.resumeSeconds, parsed.length))
    }
}
