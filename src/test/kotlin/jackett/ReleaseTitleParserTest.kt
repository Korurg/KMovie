package com.github.korurg.jackett

import com.github.korurg.jackett.ReleaseTitleParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Release names are the only title source a Jackett-born card has, so the table is the
 * contract: the localized name, the original one and the year, and no technical tail.
 */
class ReleaseTitleParserTest {

    private fun assertParsed(raw: String, name: String?, original: String?, year: Int?) {
        val parsed = ReleaseTitleParser.parse(raw)
        assertEquals(name, parsed.name, "name of $raw")
        assertEquals(original, parsed.originalName, "original name of $raw")
        assertEquals(year, parsed.year, "year of $raw")
    }

    @Test
    fun `a slash-separated release gives both names and the year`() {
        assertParsed(
            "Дюна: Часть вторая / Dune: Part Two / (2024) BDRip 1080p | Лицензия | DTS-HD",
            "Дюна: Часть вторая",
            "Dune: Part Two",
            2024,
        )
    }

    @Test
    fun `a scene file name is split at the first technical token`() {
        assertParsed("Dune.Part.Two.2024.2160p.WEB-DL.DDP5.1.Atmos.HDR.mkv", "Dune Part Two", null, 2024)
        assertParsed("Severance.S02E03.1080p.WEB-DL.mkv", "Severance", null, null)
    }

    @Test
    fun `a series release with a season pack is still a name`() {
        assertParsed(
            "Разделение / Severance / S02 (2025) WEB-DL 1080p | LostFilm",
            "Разделение",
            "Severance",
            2025,
        )
    }

    @Test
    fun `a name without any technical tail stays whole`() {
        assertParsed("Sintel", "Sintel", null, null)
        assertParsed("Дюна: Часть вторая", "Дюна: Часть вторая", null, null)
    }

    @Test
    fun `an empty or blank name has nothing to show`() {
        assertParsed("", null, null, null)
        assertParsed("   ", null, null, null)
    }

    @Test
    fun `a year alone is not a name`() {
        assertParsed("(2024) BDRip 1080p", null, null, 2024)
    }

    @Test
    fun `an unrecognized release keeps the text it has`() {
        // Better a long name than a truncated one: nothing here marks a tail.
        assertParsed("Something Strange", "Something Strange", null, null)
    }

    @Test
    fun `the year is readable on its own`() {
        assertEquals(2024, ReleaseTitleParser.year("Dune.2024.2160p.mkv"))
        assertNull(ReleaseTitleParser.year("Sintel"))
    }
}
