package com.github.korurg.feature.update.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The fields of a GitHub release the updater needs.
 *
 * Release notes (`body`) and display names are intentionally not declared: only the
 * tag, stability flags and downloadable assets matter.
 */
@Serializable
data class GitHubReleaseDto(
    /** Git tag of the release, normally `vX.Y.Z`. */
    @SerialName("tag_name")
    val tagName: String,
    /** Whether GitHub marks the release as a prerelease. */
    val prerelease: Boolean = false,
    /** Whether the release is still a draft. */
    val draft: Boolean = false,
    /** Assets attached to the release. */
    val assets: List<GitHubReleaseAssetDto> = emptyList(),
)
