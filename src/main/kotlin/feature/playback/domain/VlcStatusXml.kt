package com.github.korurg.feature.playback.domain

import com.github.korurg.shared.xml.AppXml
import io.github.oshai.kotlinlogging.KotlinLogging

private val logger = KotlinLogging.logger {}

/** XML parsing helpers for VLC's status documents and command responses. */
object VlcStatusXml {

    /** Parses [xml] and logs failures instead of throwing into the playback flow. */
    fun parseDocument(xml: String): VlcStatusDocument? = runCatching {
        AppXml.format.decodeFromString(VlcStatusDocument.serializer(), xml)
    }.onFailure { logger.error(it) { "vlc: cannot parse status XML" } }
        .getOrNull()

    /** Whether [xml] is a VLC status document rather than an error page. */
    fun isStatusResponse(xml: String): Boolean = parseDocument(xml) != null
}
