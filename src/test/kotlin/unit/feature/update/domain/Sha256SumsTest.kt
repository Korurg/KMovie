package com.github.korurg.unit.feature.update.domain

import com.github.korurg.feature.update.domain.Sha256Sums
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class Sha256SumsTest {

    private val jarHash = "a".repeat(64)
    private val bomHash = "b".repeat(64)

    @Test
    fun `parses standard sha256sum lines`() {
        val parsed = Sha256Sums.parse("$jarHash  kmovie-1.2.3.jar\n$bomHash  bom.json\n")

        assertEquals(
            mapOf("kmovie-1.2.3.jar" to jarHash, "bom.json" to bomHash),
            parsed,
        )
    }

    @Test
    fun `accepts binary mode marker and normalizes the hash`() {
        val uppercase = "A".repeat(64)

        val parsed = Sha256Sums.parse("$uppercase *kmovie-1.2.3.jar\r\n")

        assertEquals(mapOf("kmovie-1.2.3.jar" to jarHash), parsed)
    }

    @Test
    fun `rejects malformed lines and duplicate file names`() {
        assertNull(Sha256Sums.parse("not a checksum"))
        assertNull(Sha256Sums.parse("${jarHash.substring(1)}  kmovie-1.2.3.jar"))
        assertNull(Sha256Sums.parse("$jarHash  kmovie-1.2.3.jar\n$bomHash  kmovie-1.2.3.jar\n"))
    }

    @Test
    fun `a listing without the requested file has no checksum`() {
        val parsed = checkNotNull(Sha256Sums.parse("$jarHash  kmovie-1.2.3.jar\n"))

        assertNull(parsed["kmovie-1.2.4.jar"])
    }
}
