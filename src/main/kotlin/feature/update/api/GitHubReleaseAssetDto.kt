package com.github.korurg.feature.update.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One asset attached to a GitHub release. */
@Serializable
data class GitHubReleaseAssetDto(
    /** File name as published in the release. */
    val name: String,
    /** Direct download URL of the asset. */
    @SerialName("browser_download_url")
    val browserDownloadUrl: String,
)
