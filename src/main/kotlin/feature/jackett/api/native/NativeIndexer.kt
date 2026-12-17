package com.github.korurg.feature.jackett.api.native

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NativeIndexer(
    /** Name. */
    @SerialName("Name")
    val name: String? = null,
    /** Status. */
    @SerialName("Status")
    val status: String? = null,
    /** Error. */
    @SerialName("Error")
    val error: String? = null,
)
