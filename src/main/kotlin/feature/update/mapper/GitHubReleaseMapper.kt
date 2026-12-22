package com.github.korurg.feature.update.mapper

import com.github.korurg.feature.update.api.GitHubReleaseDto
import com.github.korurg.feature.update.domain.AppVersion
import com.github.korurg.feature.update.domain.AvailableRelease

private const val CHECKSUMS_ASSET_NAME = "SHA256SUMS"
private val STABLE_TAG = Regex("""^v(\d+\.\d+\.\d+)$""")

/**
 * Maps a GitHub release to the updater's downloadable release.
 *
 * Returns `null` for a prerelease/draft, a tag outside `vX.Y.Z`, or a release without
 * exactly one `kmovie-X.Y.Z.jar` and one `SHA256SUMS` asset.
 */
internal fun GitHubReleaseDto.toAvailableRelease(): AvailableRelease? {
    if (prerelease || draft) return null
    val version = STABLE_TAG.matchEntire(tagName)
        ?.groupValues
        ?.get(1)
        ?.let(AppVersion::parse)
        ?: return null
    val jarName = "kmovie-$version.jar"
    val jarAsset = assets.singleOrNull { it.name == jarName } ?: return null
    val checksumsAsset = assets.singleOrNull { it.name == CHECKSUMS_ASSET_NAME } ?: return null
    if (jarAsset.browserDownloadUrl.isBlank() || checksumsAsset.browserDownloadUrl.isBlank()) return null
    return AvailableRelease(
        version = version,
        jarUrl = jarAsset.browserDownloadUrl,
        checksumsUrl = checksumsAsset.browserDownloadUrl,
    )
}
