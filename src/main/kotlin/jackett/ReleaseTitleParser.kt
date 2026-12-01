package com.github.korurg.jackett

/**
 * The parts of a release name that are not the title.
 *
 * A Jackett release title is a scene string: `Дюна: Часть вторая / Dune: Part Two /
 * (2024) BDRip 1080p | Лицензия | DTS-HD`. The card has to show "Дюна: Часть вторая"
 * and 2024, and the whole string is also what the tracker search returns, so the
 * split is done here once instead of in a composable.
 *
 * The parser is deliberately conservative: when it cannot tell the names from the
 * technical tail it keeps more text rather than less, because a too-long name is a
 * cosmetic problem and a truncated one is a wrong card.
 */
object ReleaseTitleParser {

    private val yearToken = Regex("""(?<![0-9])(19\d{2}|20\d{2})(?![0-9])""")

    /** Tokens after which nothing is the title any more. */
    private val technicalStart = Regex(
        """(?i)(?<![a-zа-яё0-9])(?:s\d{1,2}(?:e\d{1,4}|[-.]e\d{1,4})?|season\s*\d+|сезон\s*\d+|""" +
            """(?:web[- ]?dl|web[- ]?rip|blu[- ]?ray|bdrip|brrip|dvdrip|hdrip|hd[- ]?tv|remux|""" +
            """2160p|1080p|1080i|720p|480p|4k|hdr|hevc|h\.?264|h\.?265|x264|x265|avc|""" +
            """aac|ac3|ddp|dd\+|dts|truehd|atmos|flac|mp3|""" +
            """лицензия|дубляж|многоголосый|одноголосый|профессиональный|оригинал|""" +
            """dub|subs?|rus|eng|jpn)(?![a-zа-яё0-9])""" + ")"
    )

    /** Separators that end a name slot: `/` and `|` are release conventions. */
    private val nameSeparator = Regex("""\s*[|/]\s*""")

    /**
     * Extracts what the card shows: the localized name, the original name when the
     * release carries one, and the year.
     *
     * `Дюна: Часть вторая / Dune: Part Two / (2024) BDRip …` answers
     * (`Дюна: Часть вторая`, `Dune: Part Two`, 2024); a bare `Dune.Part.Two.2024.mkv`
     * answers (`Dune Part Two`, null, 2024).
     */
    fun parse(releaseTitle: String?): ParsedReleaseTitle {
        val raw = releaseTitle?.trim().orEmpty()
        if (raw.isEmpty()) return ParsedReleaseTitle(name = null, originalName = null, year = null)

        val year = yearToken.find(raw)?.groupValues?.get(1)?.toIntOrNull()
        // Everything from the first technical token on is the tail, and the year is
        // inside it: the head is what remains.
        val head = (technicalStart.find(raw)?.let { raw.substring(0, it.range.first) } ?: raw)
            // The year lives in the name slot of most releases: `Dune.Part.Two.2024`.
            // It is dropped only as the last token, so a title that is itself a year
            // (`2012`) survives.
            .replace(Regex("""[\s._(\[-]*${year ?: " "}[\s._)\]-]*$"""), "")

        val slots = nameSeparator.split(head.trim())
            .map { it.trim().trim('(', ')', '[', ']', '-', '.', '_') }
            .filter { it.isNotBlank() }

        // A slot that is only a year or only a number is not a name.
        val names = slots.filter { slot -> slot.any { it.isLetter() } && !isYearOnly(slot) }
        if (names.isEmpty()) return ParsedReleaseTitle(name = null, originalName = null, year = year)

        val localized = cleanup(names.first())
        val original = names.getOrNull(1)?.takeIf { it != localized }?.let(::cleanup)
        return ParsedReleaseTitle(name = localized.ifBlank { null }, originalName = original, year = year)
    }

    /** The year a release name carries, if any. */
    fun year(releaseTitle: String?): Int? =
        releaseTitle?.let { yearToken.find(it)?.groupValues?.get(1)?.toIntOrNull() }

    /** Dots and underscores are scene separators: `Dune.Part.Two` reads `Dune Part Two`. */
    private fun cleanup(name: String): String =
        name.replace('.', ' ')
            .replace('_', ' ')
            .replace(Regex("""\s{2,}"""), " ")
            .trim()

    private fun isYearOnly(value: String): Boolean =
        value.length == 4 && value.all { it.isDigit() }
}

/** What a release title says about the title it offers. */
data class ParsedReleaseTitle(
    val name: String?,
    val originalName: String?,
    val year: Int?,
)
