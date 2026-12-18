package com.github.korurg.feature.playback.domain

import kotlinx.serialization.Serializable
import nl.adaptivity.xmlutil.serialization.XmlSerialName
import nl.adaptivity.xmlutil.serialization.XmlValue

/** One `info name="..."` value of a VLC status category. */
@Serializable
@XmlSerialName("info", "", "")
data class VlcStatusInfo(
    /** Info key. */
    @XmlSerialName("name", "", "") val name: String = "",
    /** Info value. */
    @XmlValue(true) val value: String = "",
)
