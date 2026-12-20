package com.github.korurg.unit.feature.playback

import com.github.korurg.feature.playback.domain.VlcStatusXml
import com.github.korurg.feature.playback.domain.parseAudioStreams
import com.github.korurg.feature.playback.domain.parseVlcStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The XML status is decoded into DTOs and malformed documents fall back safely. */
class VlcStatusXmlTest {

    private val document = """
        <?xml version="1.0" encoding="utf-8" standalone="yes" ?>
        <root>
          <state>Paused</state>
          <time>42</time>
          <length>120</length>
          <position>0.35</position>
          <rate>1</rate>
          <information>
            <category name="meta">
              <info name='filename'>film.mkv</info>
            </category>
            <category name='Stream 0'>
              <info name='Type'>Video</info>
            </category>
            <category name='Stream 1'>
              <info name='Decoded channels'>Stereo</info>
              <info name='Type'>Audio</info>
              <info name='Codec'>AAC</info>
              <info name='Description'>Title</info>
              <info name='Language'>Russian</info>
            </category>
          </information>
          <stats>
            <displayed_pictures>10</displayed_pictures>
          </stats>
        </root>
    """.trimIndent()

    @Test
    fun `a real status document is decoded into dto objects`() {
        val parsed = assertNotNull(VlcStatusXml.parseDocument(document))

        assertEquals("Paused", parsed.state)
        assertEquals(42, parsed.time)
        assertEquals(120, parsed.length)
        assertEquals(0.35f, parsed.position)
        assertEquals(listOf("meta", "Stream 0", "Stream 1"), parsed.information.categories.map { it.name })
        val audio = parsed.information.categories.last()
        assertEquals("AAC", audio.infos.first { it.name == "Codec" }.value)
        assertEquals("Audio", audio.infos.first { it.name == "Type" }.value)
    }

    @Test
    fun `malformed status xml falls back to a neutral status`() {
        val status = parseVlcStatus("<root><state>playing")

        assertEquals("", status.state)
        assertEquals(0, status.time)
        assertEquals(0, status.length)
        assertEquals(0f, status.position)
        assertTrue(status.audioStreams.isEmpty())
        assertEquals(emptyList(), parseAudioStreams("not xml"))
    }

    @Test
    fun `a command response is a status document only when its root is root`() {
        assertTrue(VlcStatusXml.isStatusResponse("<root><state>playing</state></root>"))
        assertFalse(VlcStatusXml.isStatusResponse("<html><body>error</body></html>"))
        assertFalse(VlcStatusXml.isStatusResponse(""))
        assertFalse(VlcStatusXml.isStatusResponse("<root>"))
    }
}
