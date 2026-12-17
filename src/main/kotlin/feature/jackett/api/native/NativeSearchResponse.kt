package com.github.korurg.feature.jackett.api.native

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NativeSearchResponse(
    /** Results. */
    @SerialName("Results")
    val results: List<NativeRelease>,
    /** Indexers. */
    @SerialName("Indexers")
    val indexers: List<NativeIndexer>? = null,
    /** Whether jacred. */
    @SerialName("jacred")
    val jacred: Boolean? = null,
)
