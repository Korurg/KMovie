package com.github.korurg.unit.feature.playback

import com.github.korurg.feature.playback.domain.parseAudioStreams
import com.github.korurg.feature.playback.domain.parseVlcStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VlcStatusAudioTest {

    /** A two-audio-track file, shape captured from a real VLC 3.0 status.xml. */
    private val playing = """
        <?xml version="1.0" encoding="utf-8" standalone="yes" ?>
        <root>
          <state>playing</state>
          <time>31</time>
          <length>60</length>
          <position>0.53</position>
          <information>
            <category name="meta">
              <info name='filename'>two-audio-long.mkv</info>
            </category>
            <category name='Stream 0'>
              <info name='Codec'>H264 - MPEG-4 AVC (part 10) (avc1)</info>
              <info name='Type'>Video</info>
            </category>
            <category name='Stream 1'>
              <info name='Decoded channels'>Stereo</info>
              <info name='Codec'>MPEG AAC Audio (mp4a)</info>
              <info name='Description'>LostFilm Demo</info>
              <info name='Language'>Russian</info>
              <info name='Type'>Audio</info>
            </category>
            <category name='Stream 2'>
              <info name='Codec'>MPEG AAC Audio (mp4a)</info>
              <info name='Description'>Yakuza Demo</info>
              <info name='Language'>Russian</info>
              <info name='Type'>Audio</info>
            </category>
          </information>
        </root>
    """.trimIndent()

    @Test
    fun `audio streams are listed by number with their studio names`() {
        val streams = parseAudioStreams(playing)

        // Video is Stream 0 and never lands in the audio list.
        assertEquals(listOf(1, 2), streams.map { it.streamIndex })
        assertEquals("LostFilm Demo", streams[0].title)
        assertEquals("Yakuza Demo", streams[1].title)
        assertEquals("Russian", streams[0].language)
        assertTrue(streams[0].codec!!.contains("AAC"))
    }

    @Test
    fun `a decoded stream carries the mark`() {
        val streams = parseAudioStreams(playing)

        assertTrue(streams[0].decoded, "the started stream decodes first")
        assertFalse(streams[1].decoded)
    }

    @Test
    fun `a status without an information section carries no streams`() {
        assertEquals(emptyList(), parseAudioStreams("<root><state>stopped</state></root>"))
    }

    @Test
    fun `the parsed status carries the streams alongside the playhead`() {
        val status = parseVlcStatus(playing)

        assertEquals(31, status.time)
        assertEquals(listOf(1, 2), status.audioStreams.map { it.streamIndex })
    }
}
