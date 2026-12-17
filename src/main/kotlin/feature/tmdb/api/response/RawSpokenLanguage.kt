package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One entry of a title's `spoken_languages`. */
@Serializable
data class RawSpokenLanguage(
    /** Iso. */
    @SerialName("iso_639_1") val iso: String = "",
    /** Name. */
    val name: String = "",
)
