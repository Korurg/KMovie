package com.github.korurg.feature.jackett

import com.github.korurg.feature.jackett.domain.JackettIndexerInfo
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

/** Parses Jackett's Torznab `t=indexers` XML response. */
object JackettIndexersParser {

    fun parse(xml: String): List<JackettIndexerInfo> {
        if (xml.isBlank()) return emptyList()
        val factory = DocumentBuilderFactory.newInstance()
        runCatching { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            .onFailure { logger.debug(it) { "jackett: cannot harden the XML parser" } }
        runCatching { factory.isExpandEntityReferences = false }
            .onFailure { logger.debug(it) { "jackett: cannot disable external entities" } }
        val document = runCatching { factory.newDocumentBuilder().parse(InputSource(StringReader(xml))) }
            .onFailure { logger.debug(it) { "jackett: cannot parse the indexers response" } }
            .getOrNull()
            ?: return emptyList()
        val nodes = document.getElementsByTagName("indexer")
        return (0 until nodes.length).mapNotNull { index ->
            val element = nodes.item(index) as? Element ?: return@mapNotNull null
            val id = element.getAttribute("id").trim()
            if (id.isBlank()) {
                null
            } else {
                val title = element.childText("title").ifBlank { id }
                val type = element.childText("type").ifBlank { "unknown" }
                JackettIndexerInfo(id = id, title = title, type = type)
            }
        }
    }

    private fun Element.childText(tag: String): String {
        val nodes = getElementsByTagName(tag)
        return nodes.item(0)?.textContent.orEmpty().trim()
    }
}
