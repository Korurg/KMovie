package com.github.korurg.feature.jackett.api.native

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NativeInfo(
    /** Quality. */
    @SerialName("quality")
    val quality: Int? = null,
    /** Videotype. */
    @SerialName("videotype")
    val videotype: String? = null,
    /** Voices. */
    @SerialName("voices")
    val voices: List<String>? = null,
    /** Types. */
    @SerialName("types")
    val types: List<String>? = null,
    /** Name. */
    @SerialName("name")
    val name: String? = null,
    /** Originalname. */
    @SerialName("originalname")
    val originalname: String? = null,
    /** Relased. */
    @SerialName("relased")
    val relased: Int? = null,
    /** Size name. */
    @SerialName("sizeName")
    val sizeName: String? = null,
    /** Seasons. */
    @SerialName("seasons")
    val seasons: List<Int>? = null,
)
