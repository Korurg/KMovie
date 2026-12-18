package com.github.korurg.feature.playback.domain

private val STREAM_CATEGORY = Regex("""Stream (\d+)""")

/**
 * Parses the status document. VLC omits tags while idle, so every field falls back
 * to a neutral value instead of failing the whole read.
 */
fun parseVlcStatus(xml: String): VlcStatus {
    val document = VlcStatusXml.parseDocument(xml)
        ?: return VlcStatus(state = "", time = 0, length = 0, position = 0f)
    return VlcStatus(
        state = document.state.trim().lowercase(),
        time = document.time,
        length = document.length,
        position = document.position,
        audioStreams = document.information.audioStreams(),
    )
}

/**
 * The audio streams from the status document's information section.
 *
 * Each stream is a `<category name='Stream N'>` block of `<info name='…'>` pairs:
 * `Description` carries the title tag (where the studio name lives), `Language`
 * and `Codec` describe the stream, and `Decoded channels` is present only once
 * the stream's decoder was created. The document never says which stream is
 * playing, so every entry is kept and the caller decides.
 */
fun parseAudioStreams(xml: String): List<VlcAudioStream> =
    VlcStatusXml.parseDocument(xml)?.information?.audioStreams().orEmpty()

private fun VlcStatusInformation.audioStreams(): List<VlcAudioStream> =
    categories.mapNotNull(VlcStatusCategory::toAudioStream).sortedBy { it.streamIndex }

private fun VlcStatusCategory.toAudioStream(): VlcAudioStream? {
    val streamIndex = STREAM_CATEGORY.matchEntire(name.trim())?.groupValues?.get(1)?.toIntOrNull()
        ?: return null
    val values = infos.associate { it.name to it.value.trim() }
    if (!values["Type"].equals("Audio", ignoreCase = true)) return null
    return VlcAudioStream(
        streamIndex = streamIndex,
        title = values["Description"]?.takeIf { it.isNotBlank() },
        language = values["Language"]?.takeIf { it.isNotBlank() },
        codec = values["Codec"]?.takeIf { it.isNotBlank() },
        decoded = "Decoded channels" in values,
    )
}
