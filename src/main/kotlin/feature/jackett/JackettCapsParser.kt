package com.github.korurg.feature.jackett

import com.github.korurg.feature.jackett.api.torznab.TorznabCaps
import com.github.korurg.feature.jackett.api.torznab.TorznabError
import com.github.korurg.shared.xml.AppXml

/** Distinguishes a Torznab `caps` response from an `<error>` rejection. */
object JackettCapsParser {

    /** Decodes the XML instead of looking for substrings in an error page. */
    fun acceptsApiKey(xml: String): Boolean {
        if (xml.isBlank()) {
            logger.error { "jackett: empty caps response" }
            return false
        }
        val caps = runCatching { AppXml.format.decodeFromString(TorznabCaps.serializer(), xml) }.getOrNull()
        if (caps != null) return true
        val error = runCatching { AppXml.format.decodeFromString(TorznabError.serializer(), xml) }
            .onFailure { logger.error(it) { "jackett: cannot parse caps response" } }
            .getOrNull() ?: return false
        logger.warn { "jackett: caps request rejected (code ${error.code}): ${error.description}" }
        return false
    }
}
