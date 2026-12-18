package com.github.korurg.feature.jackett.api.torznab

import kotlinx.serialization.Serializable
import nl.adaptivity.xmlutil.serialization.XmlSerialName

/** Torznab `t=caps` response; only the root marker matters for the key check. */
@Serializable
@XmlSerialName("caps", "", "")
class TorznabCaps
