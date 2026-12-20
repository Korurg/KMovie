package com.github.korurg.feature.jackett.client

import com.github.korurg.feature.jackett.api.torznab.TorznabIndexers
import com.github.korurg.feature.jackett.domain.JackettIndexerInfo
import com.github.korurg.shared.xml.AppXml
import io.github.oshai.kotlinlogging.KotlinLogging

private val logger = KotlinLogging.logger {}

/** Parses Jackett's Torznab `t=indexers` XML response. */
object JackettIndexersParser {

    /** Returns the configured indexers, or an empty list when the response is malformed. */
    fun parse(xml: String): List<JackettIndexerInfo> {
        if (xml.isBlank()) return emptyList()
        val document = runCatching { AppXml.format.decodeFromString(TorznabIndexers.serializer(), xml) }
            .onFailure { logger.error(it) { "jackett: cannot parse the indexers response" } }
            .getOrNull() ?: return emptyList()
        return document.indexers.mapNotNull { indexer ->
            val id = indexer.id.trim()
            if (id.isBlank()) {
                null
            } else {
                JackettIndexerInfo(
                    id = id,
                    title = indexer.title.trim().ifBlank { id },
                    type = indexer.type.trim().ifBlank { "unknown" },
                )
            }
        }
    }
}
