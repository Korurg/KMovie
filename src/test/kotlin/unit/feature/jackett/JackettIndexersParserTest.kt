package com.github.korurg.unit.feature.jackett

import com.github.korurg.feature.jackett.client.JackettIndexersParser
import kotlin.test.Test
import kotlin.test.assertEquals

class JackettIndexersParserTest {

    @Test
    fun `configured indexers are parsed with title and type`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <indexers>
              <indexer id="1337x" configured="true">
                <title>1337x</title>
                <type>public</type>
                <caps/>
              </indexer>
              <indexer id="rutracker" configured="true">
                <title>RuTracker.org</title>
                <type>semi-private</type>
              </indexer>
            </indexers>
        """.trimIndent()

        val indexers = JackettIndexersParser.parse(xml)

        assertEquals(2, indexers.size)
        assertEquals("1337x", indexers[0].id)
        assertEquals("1337x", indexers[0].title)
        assertEquals("public", indexers[0].type)
        assertEquals("rutracker", indexers[1].id)
        assertEquals("RuTracker.org", indexers[1].title)
        assertEquals("semi-private", indexers[1].type)
    }

    @Test
    fun `a malformed or empty response yields no indexers`() {
        assertEquals(emptyList(), JackettIndexersParser.parse(""))
        assertEquals(emptyList(), JackettIndexersParser.parse("not xml"))
    }
}
