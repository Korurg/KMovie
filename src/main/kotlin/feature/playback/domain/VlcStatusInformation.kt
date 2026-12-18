package com.github.korurg.feature.playback.domain

import kotlinx.serialization.Serializable
import nl.adaptivity.xmlutil.serialization.XmlElement
import nl.adaptivity.xmlutil.serialization.XmlSerialName

/** The `information` section of the VLC status document. */
@Serializable
@XmlSerialName("information", "", "")
data class VlcStatusInformation(
    /** Metadata and stream categories. */
    @XmlElement(true) val categories: List<VlcStatusCategory> = emptyList(),
)
