package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `/3/configuration`: API availability plus the image CDN base URL. */
@Serializable
data class RawConfiguration(
    /** Images. */
    val images: RawImageConfiguration = RawImageConfiguration(),
    /** Change keys. */
    @SerialName("change_keys") val changeKeys: List<String> = emptyList(),
)
