package com.github.korurg.feature.playback.domain

import kotlinx.serialization.Serializable
import nl.adaptivity.xmlutil.serialization.XmlElement
import nl.adaptivity.xmlutil.serialization.XmlSerialName

/** The `root` document of VLC's HTTP status interface. */
@Serializable
@XmlSerialName("root", "", "")
data class VlcStatusDocument(
    /** Playback state. */
    @XmlElement(true) val state: String = "",
    /** Playhead in seconds. */
    @XmlElement(true) val time: Int = 0,
    /** Media duration in seconds. */
    @XmlElement(true) val length: Int = 0,
    /** Playhead fraction. */
    @XmlElement(true) val position: Float = 0f,
    /** Media information. */
    @XmlElement(true) val information: VlcStatusInformation = VlcStatusInformation(),
)
