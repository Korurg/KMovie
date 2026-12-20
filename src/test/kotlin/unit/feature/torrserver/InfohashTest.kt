package com.github.korurg.unit.feature.torrserver

import com.github.korurg.feature.torrserver.domain.extractInfohash
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The infohash is the only key that ties a database row to a TorrServer torrent,
 * and it is derived locally so the row can be written before the server answers.
 */
class InfohashTest {

    private val hash = "08ada5a7a6183aae1e09d831df6748d566095a10"

    @Test
    fun `hex hash is taken from a magnet`() {
        assertEquals(hash, extractInfohash("magnet:?xt=urn:btih:$hash&dn=Sintel"))
        assertEquals(hash, extractInfohash("magnet:?xt=urn:btih:${hash.uppercase()}&dn=Dune"))
    }

    @Test
    fun `magnet with other parameters and trackers still yields the hash`() {
        val magnet = "magnet:?dn=Dune&tr=udp%3A%2F%2Ftracker.example%3A80&xt=urn:btih:$hash"

        assertEquals(hash, extractInfohash(magnet))
    }

    @Test
    fun `base32 hash is decoded to the same hex`() {
        // Same infohash as above, base32-encoded.
        val base32 = "BCW2LJ5GDA5K4HQJ3AY56Z2I2VTASWQQ"

        assertEquals(hash, extractInfohash("magnet:?xt=urn:btih:$base32"))
    }

    @Test
    fun `a bare hash is accepted`() {
        assertEquals(hash, extractInfohash(hash))
        assertEquals(hash, extractInfohash("  $hash  "))
    }

    @Test
    fun `unsupported links return null so the caller falls back to the server hash`() {
        assertNull(extractInfohash("https://example.org/file.torrent"))
        assertNull(extractInfohash("torrs://token"))
        assertNull(extractInfohash(""))
        assertNull(extractInfohash("magnet:?dn=no-hash"))
        assertNull(extractInfohash("magnet:?xt=urn:btih:tooShort"))
    }
}
