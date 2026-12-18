package com.github.korurg.feature.jackett.api.torznab

import kotlinx.serialization.Serializable
import nl.adaptivity.xmlutil.serialization.XmlElement
import nl.adaptivity.xmlutil.serialization.XmlSerialName

/** One `<indexer>` entry of the Torznab `t=indexers` response. */
@Serializable
@XmlSerialName("indexer", "", "")
data class TorznabIndexer(
    /** Indexer identifier. */
    @XmlSerialName("id", "", "") val id: String = "",
    /** Display title. */
    @XmlElement(true) val title: String = "",
    /** Indexer type. */
    @XmlElement(true) val type: String = "",
)
