package com.github.korurg.feature.search.domain

/** The parts of a release name that are not the title. */
object SearchReleaseTitleParser {

    private val yearToken = Regex("""(?<![0-9])(19\d{2}|20\d{2})(?![0-9])""")

    /** Tokens after which nothing is the title any more. */
    private val technicalStart = Regex(
        """(?i)(?<![a-zа-яё0-9])(?:s\d{1,2}(?:e\d{1,4}|[-.]e\d{1,4})?|season\s*\d+|сезон\s*\d+|""" +
            """(?:web[- ]?dl|web[- ]?rip|blu[- ]?ray|bdrip|brrip|dvdrip|hdrip|hd[- ]?tv|remux|""" +
            """2160p|1080p|1080i|720p|480p|4k|hdr|hevc|h\.?264|h\.?265|x264|x265|avc|""" +
            """aac|ac3|ddp|dd\+|dts|truehd|atmos|flac|mp3|""" +
            """лицензия|дубляж|многоголосый|одноголосый|профессиональный|оригинал|""" +
            """dub|subs?|rus|eng|jpn)(?![a-zа-яё0-9])""" + ")",
    )

    /** Separators that end a name slot: `/` and `|` are release conventions. */
    private val nameSeparator = Regex("""\s*[|/]\s*""")

    /**
     * Extracts what the card shows: the localized name, the original name when the
     * release carries one, and the year.
     */
    fun parse(releaseTitle: String?): SearchParsedReleaseTitle {
        val raw = releaseTitle?.trim().orEmpty()
        if (raw.isEmpty()) return SearchParsedReleaseTitle(name = null, originalName = null, year = null)

        val year = yearToken.find(raw)?.groupValues?.get(1)?.toIntOrNull()
        val head = (technicalStart.find(raw)?.let { raw.substring(0, it.range.first) } ?: raw)
            .replace(Regex("""[\s._(\[-]*${year ?: " "}[\s._)\]-]*$"""), "")

        val slots = nameSeparator.split(head.trim())
            .map { it.trim().trim('(', ')', '[', ']', '-', '.', '_') }
            .filter { it.isNotBlank() }

        val names = slots.filter { slot -> slot.any { it.isLetter() } && !isYearOnly(slot) }
        if (names.isEmpty()) return SearchParsedReleaseTitle(name = null, originalName = null, year = year)

        val localized = cleanup(names.first())
        val original = names.getOrNull(1)?.takeIf { it != localized }?.let(::cleanup)
        return SearchParsedReleaseTitle(name = localized.ifBlank { null }, originalName = original, year = year)
    }

    /** The year a release name carries, if any. */
    fun year(releaseTitle: String?): Int? = releaseTitle?.let { yearToken.find(it)?.groupValues?.get(1)?.toIntOrNull() }

    private fun cleanup(name: String): String = name.replace('.', ' ')
        .replace('_', ' ')
        .replace(Regex("""\s{2,}"""), " ")
        .trim()

    private const val YEAR_LENGTH = 4

    private fun isYearOnly(value: String): Boolean = value.length == YEAR_LENGTH && value.all { it.isDigit() }
}
