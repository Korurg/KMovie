package com.github.korurg.unit.feature.update.api

import com.github.korurg.feature.update.api.GitHubReleaseAssetDto
import com.github.korurg.feature.update.api.GitHubReleaseDto
import com.github.korurg.shared.serialization.AppJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GitHubReleaseDtoTest {

    private val json = AppJson.network

    @Test
    fun `release reads the tag stability flags and nested assets`() {
        val wire = """
            {
              "tag_name": "v1.2.3",
              "name": "kmovie v1.2.3",
              "body": "release notes are ignored",
              "prerelease": true,
              "draft": true,
              "assets": [
                {
                  "name": "kmovie-1.2.3.jar",
                  "browser_download_url": "https://example.test/kmovie-1.2.3.jar"
                },
                {
                  "name": "SHA256SUMS",
                  "browser_download_url": "https://example.test/SHA256SUMS"
                }
              ]
            }
        """.trimIndent()

        val release = json.decodeFromString<GitHubReleaseDto>(wire)

        assertEquals("v1.2.3", release.tagName)
        assertTrue(release.prerelease)
        assertTrue(release.draft)
        assertEquals(
            listOf(
                GitHubReleaseAssetDto(
                    name = "kmovie-1.2.3.jar",
                    browserDownloadUrl = "https://example.test/kmovie-1.2.3.jar",
                ),
                GitHubReleaseAssetDto(
                    name = "SHA256SUMS",
                    browserDownloadUrl = "https://example.test/SHA256SUMS",
                ),
            ),
            release.assets,
        )
    }

    @Test
    fun `optional stability flags and assets default when absent`() {
        val release = json.decodeFromString<GitHubReleaseDto>("""{"tag_name":"v1.2.3"}""")

        assertEquals("v1.2.3", release.tagName)
        assertFalse(release.prerelease)
        assertFalse(release.draft)
        assertTrue(release.assets.isEmpty())
    }
}
