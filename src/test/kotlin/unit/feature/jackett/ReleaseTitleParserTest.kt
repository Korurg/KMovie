package com.github.korurg.unit.feature.jackett

import com.github.korurg.feature.jackett.domain.ReleaseTitleParser
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Release names are the only title source a Jackett-born card has, so these tables are
 * the contract: the localized name, the original one and the year, and no technical
 * tail. A case per row means a failure names the release that broke.
 */
class ReleaseTitleParserTest {

    private fun assertParsed(raw: String, name: String?, original: String?, year: Int?) {
        val parsed = ReleaseTitleParser.parse(raw)
        assertEquals(name, parsed.name, "name of $raw")
        assertEquals(original, parsed.originalName, "original name of $raw")
        assertEquals(year, parsed.year, "year of $raw")
    }

    @ParameterizedTest(name = "slash-separated: {0}")
    @CsvSource(
        delimiterString = "\u0001",
        value = [
            "Дюна: Часть вторая / Dune: Part Two / (2024) BDRip 1080p | Лицензия | DTS-HD" +
                "\u0001Дюна: Часть вторая\u0001Dune: Part Two\u00012024",
            "Разделение / Severance / S02 (2025) WEB-DL 1080p | LostFilm\u0001Разделение\u0001Severance\u00012025",
        ],
    )
    fun `a slash-separated release gives both names and the year`(
        raw: String,
        name: String,
        original: String,
        year: Int,
    ) {
        assertParsed(raw, name, original, year)
    }

    @ParameterizedTest(name = "scene file: {0}")
    @CsvSource(
        delimiterString = "\u0001",
        value = [
            "Dune.Part.Two.2024.2160p.WEB-DL.DDP5.1.Atmos.HDR.mkv\u0001Dune Part Two\u00012024",
            "Severance.S02E03.1080p.WEB-DL.mkv\u0001Severance\u0001",
        ],
    )
    fun `a scene file name is split at the first technical token`(raw: String, name: String, year: String?) {
        assertParsed(raw, name, null, year?.toIntOrNull())
    }

    @ParameterizedTest(name = "no technical tail: {0}")
    @CsvSource(
        delimiterString = "\u0001",
        value = [
            "Sintel\u0001Sintel",
            "Дюна: Часть вторая\u0001Дюна: Часть вторая",
            // Better a long name than a truncated one: nothing here marks a tail.
            "Something Strange\u0001Something Strange",
        ],
    )
    fun `a name without any technical tail stays whole`(raw: String, name: String) {
        assertParsed(raw, name, null, null)
    }

    @ParameterizedTest(name = "empty: '{0}'")
    @CsvSource(value = ["''", "'   '"], quoteCharacter = '\u0000')
    fun `an empty or blank name has nothing to show`(raw: String) {
        assertParsed(raw, null, null, null)
    }

    @Test
    fun `a year alone is not a name`() {
        assertParsed("(2024) BDRip 1080p", null, null, 2024)
    }

    @Test
    fun `the year is readable on its own`() {
        assertEquals(2024, ReleaseTitleParser.year("Dune.2024.2160p.mkv"))
        assertNull(ReleaseTitleParser.year("Sintel"))
    }
}
