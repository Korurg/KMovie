package com.github.korurg.feature.jackett.api.torznab

import kotlinx.serialization.Serializable
import nl.adaptivity.xmlutil.serialization.XmlSerialName

/** Torznab error response such as a rejected API key. */
@Serializable
@XmlSerialName("error", "", "")
data class TorznabError(
    /** Error code. */
    @XmlSerialName("code", "", "") val code: String = "",
    /** Human-readable error description. */
    @XmlSerialName("description", "", "") val description: String = "",
)
