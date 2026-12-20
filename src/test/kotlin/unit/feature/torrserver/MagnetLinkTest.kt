package com.github.korurg.unit.feature.torrserver

import com.github.korurg.feature.torrserver.domain.extractInfohash
import com.github.korurg.feature.torrserver.domain.magnetLink
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The torrents screen copies a magnet because TorrServer only reports the hash.
 *
 * The link is what the user pastes into another client, so it must be a real magnet
 * for the very same torrent and must not be offered for something that is not an
 * infohash.
 */
class MagnetLinkTest {

    private val hash = "08ada5a7a6183aae1e09d831df6748d566095a10"

    @Test
    fun `a hex hash becomes a magnet`() {
        assertEquals("magnet:?xt=urn:btih:$hash", magnetLink(hash))
    }

    @Test
    fun `the hash is normalized to lowercase`() {
        assertEquals("magnet:?xt=urn:btih:$hash", magnetLink(hash.uppercase()))
        assertEquals("magnet:?xt=urn:btih:$hash", magnetLink("  $hash  "))
    }

    @Test
    fun `the name is the display name, percent-encoded`() {
        assertEquals(
            "magnet:?xt=urn:btih:$hash&dn=Dune+Part+Two+%282024%29",
            magnetLink(hash, "Dune Part Two (2024)"),
        )
    }

    @Test
    fun `a blank name is left out`() {
        assertEquals("magnet:?xt=urn:btih:$hash", magnetLink(hash, "   "))
        assertEquals("magnet:?xt=urn:btih:$hash", magnetLink(hash, null))
    }

    @Test
    fun `anything that is not an infohash has no magnet`() {
        assertNull(magnetLink(""))
        assertNull(magnetLink("abc"))
        assertNull(magnetLink("zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz"))
        assertNull(magnetLink("08ada5a7a6183aae1e09d831df6748d566095a1"))
    }

    @Test
    fun `the magnet parses back to the same infohash`() {
        val magnet = magnetLink(hash, "Dune")

        assertEquals(hash, extractInfohash(magnet!!))
    }
}
