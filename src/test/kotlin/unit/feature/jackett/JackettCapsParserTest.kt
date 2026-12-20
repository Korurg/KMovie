package com.github.korurg.unit.feature.jackett

import com.github.korurg.feature.jackett.client.JackettCapsParser
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Torznab caps check reads typed XML instead of looking for substrings. */
class JackettCapsParserTest {

    private val caps = """
        <?xml version="1.0" encoding="UTF-8"?>
        <caps>
          <server title="Jackett" version="0.22.1.0" />
          <limits max="100" default="100" />
          <searching>
            <search available="yes" supportedParams="q" />
          </searching>
          <categories>
            <category id="2000" name="Movies">
              <subcat id="2040" name="HD" />
            </category>
          </categories>
        </caps>
    """.trimIndent()

    private val invalidKey = """
        <?xml version="1.0" encoding="UTF-8"?>
        <error code="100" description="Invalid API key" />
    """.trimIndent()

    @Test
    fun `a caps document means the api key is accepted`() {
        assertTrue(JackettCapsParser.acceptsApiKey(caps))
    }

    @Test
    fun `an error document means the api key is rejected`() {
        assertFalse(JackettCapsParser.acceptsApiKey(invalidKey))
    }

    @Test
    fun `malformed or unrelated responses are rejected`() {
        assertFalse(JackettCapsParser.acceptsApiKey("<html><body>login</body></html>"))
        assertFalse(JackettCapsParser.acceptsApiKey("not xml"))
        assertFalse(JackettCapsParser.acceptsApiKey(""))
        assertFalse(JackettCapsParser.acceptsApiKey("<caps>"))
    }
}
