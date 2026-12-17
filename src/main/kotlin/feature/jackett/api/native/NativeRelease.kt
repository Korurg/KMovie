package com.github.korurg.feature.jackett.api.native

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NativeRelease(
    /** Tracker. */
    @SerialName("Tracker")
    val tracker: String? = null,
    /** Details. */
    @SerialName("Details")
    val details: String? = null,
    /** Title. */
    @SerialName("Title")
    val title: String? = null,
    /** Size. */
    @SerialName("Size")
    val size: Long? = null,
    /** Publish date. */
    @SerialName("PublishDate")
    val publishDate: String? = null,
    /** Category. */
    @SerialName("Category")
    val category: List<Int>? = null,
    /** Category desc. */
    @SerialName("CategoryDesc")
    val categoryDesc: String? = null,
    /** Seeders. */
    @SerialName("Seeders")
    val seeders: Int? = null,
    /** Peers. */
    @SerialName("Peers")
    val peers: Int? = null,
    /** Magnet uri. */
    @SerialName("MagnetUri")
    val magnetUri: String? = null,
    /** Link. */
    @SerialName("Link")
    val link: String? = null,
    /** Guid. */
    @SerialName("Guid")
    val guid: String? = null,
    /** Languages. */
    @SerialName("Languages")
    val languages: List<String>? = null,
    /** Ffprobe. */
    @SerialName("ffprobe")
    @Serializable(with = NativeProbeStreamListSerializer::class)
    val ffprobe: List<NativeProbeStream>? = null,
    /** Info. */
    @SerialName("info")
    val info: NativeInfo? = null,
)
