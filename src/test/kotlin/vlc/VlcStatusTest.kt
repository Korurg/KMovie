package vlc

import com.github.korurg.vlc.domain.parseVlcStatus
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
        assertFalse(parsed.isFinished)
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
        assertTrue(parseVlcStatus(status("playing", time = 887, length = 888, position = 0.999f)).isFinished)
        assertFalse(parseVlcStatus(status("playing", time = 800, length = 888, position = 0.9f)).isFinished)
        // The same share whatever the length: an episode is not judged by a film's
        // margin of a few seconds.
        assertTrue(parseVlcStatus(status("playing", time = 1_140, length = 1_200, position = 0.95f)).isFinished)
        assertFalse(parseVlcStatus(status("playing", time = 1_080, length = 1_200, position = 0.9f)).isFinished)
    }

    @Test
    fun `an idle document without tags does not fail`() {
        val parsed = parseVlcStatus("<root><state>stopped</state></root>")

        assertEquals("stopped", parsed.state)
        assertEquals(0, parsed.time)
        assertEquals(0, parsed.length)
        assertFalse(parsed.isFinished)
    }
}
