package com.github.korurg.feature.playback.domain

import kotlinx.serialization.Serializable
import nl.adaptivity.xmlutil.serialization.XmlElement
import nl.adaptivity.xmlutil.serialization.XmlSerialName

/** One `category` block of the VLC status information. */
@Serializable
@XmlSerialName("category", "", "")
data class VlcStatusCategory(
    /** Category name such as `meta` or `Stream 1`. */
    @XmlSerialName("name", "", "") val name: String = "",
    /** `info` entries of the category. */
    @XmlElement(true) val infos: List<VlcStatusInfo> = emptyList(),
)
