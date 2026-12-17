package com.github.korurg.feature.playback.domain

private fun xmlTag(xml: String, tag: String): String? = Regex("<$tag>(.*?)</$tag>", RegexOption.DOT_MATCHES_ALL)
    .find(xml)?.groupValues?.get(1)?.trim()

/**
 * Parses the status document. VLC omits tags while idle, so every field falls back
 * to a neutral value instead of failing the whole read.
 */
fun parseVlcStatus(xml: String): VlcStatus = VlcStatus(
    state = xmlTag(xml, "state")?.lowercase().orEmpty(),
    time = xmlTag(xml, "time")?.toIntOrNull() ?: 0,
    length = xmlTag(xml, "length")?.toIntOrNull() ?: 0,
    position = xmlTag(xml, "position")?.toFloatOrNull() ?: 0f,
    audioStreams = parseAudioStreams(xml),
)

/**
 * The audio streams from the status document's information section.
 *
 * Each stream is a `<category name='Stream N'>` block of `<info name='…'>` pairs:
 * `Description` carries the title tag (where the studio name lives), `Language`
 * and `Codec` describe the stream, and `Decoded channels` is present only once
 * the stream's decoder was created. The document never says which stream is
 * playing, so every entry is kept and the caller decides.
 */
fun parseAudioStreams(xml: String): List<VlcAudioStream> {
    val category = Regex("""<category name=['"]Stream (\d+)['"]>(.*?)</category>""", RegexOption.DOT_MATCHES_ALL)
    val info = Regex("""<info name=['"]([^'"]+)['"]>([^<]*)</info>""")
    return category.findAll(xml).mapNotNull { match ->
        val index = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
        val values = info.findAll(match.groupValues[2]).associate { it.groupValues[1] to it.groupValues[2].trim() }
        if (values["Type"]?.equals("Audio", ignoreCase = true) != true) return@mapNotNull null
        VlcAudioStream(
            streamIndex = index,
            title = values["Description"]?.takeIf { it.isNotBlank() },
            language = values["Language"]?.takeIf { it.isNotBlank() },
            codec = values["Codec"]?.takeIf { it.isNotBlank() },
            decoded = "Decoded channels" in values,
        )
    }.sortedBy { it.streamIndex }.toList()
}
