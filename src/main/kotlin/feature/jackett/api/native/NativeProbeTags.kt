package com.github.korurg.feature.jackett.api.native

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NativeProbeTags(
    /** Language. */
    @SerialName("language")
    val language: String? = null,
    /** Duration. */
    @SerialName("DURATION")
    val duration: String? = null,
    /** Title. */
    @SerialName("title")
    val title: String? = null,
)
