package com.github.korurg.feature.jackett.api.native

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NativeProbeStream(
    /** Index. */
    @SerialName("index")
    val index: Int? = null,
    /** Codec name. */
    @SerialName("codec_name")
    val codecName: String? = null,
    /** Codec type. */
    @SerialName("codec_type")
    val codecType: String? = null,
    /** Width. */
    @SerialName("width")
    val width: Int? = null,
    /** Height. */
    @SerialName("height")
    val height: Int? = null,
    /** Coded width. */
    @SerialName("coded_width")
    val codedWidth: Int? = null,
    /** Coded height. */
    @SerialName("coded_height")
    val codedHeight: Int? = null,
    /** Channels. */
    @SerialName("channels")
    val channels: Int? = null,
    /** Tags. */
    @SerialName("tags")
    val tags: NativeProbeTags? = null,
)
