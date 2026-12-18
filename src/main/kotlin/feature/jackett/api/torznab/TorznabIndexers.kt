package com.github.korurg.feature.jackett.api.torznab

import kotlinx.serialization.Serializable
import nl.adaptivity.xmlutil.serialization.XmlElement
import nl.adaptivity.xmlutil.serialization.XmlSerialName

/** Torznab `t=indexers` response. */
@Serializable
@XmlSerialName("indexers", "", "")
data class TorznabIndexers(
    /** Configured indexers. */
    @XmlElement(true) val indexers: List<TorznabIndexer> = emptyList(),
)
