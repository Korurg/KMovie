package com.github.korurg.feature.update.client

import com.github.korurg.feature.update.api.GitHubReleaseDto
import com.github.korurg.feature.update.domain.AvailableRelease
import com.github.korurg.feature.update.exception.UpdateException
import com.github.korurg.feature.update.mapper.toAvailableRelease
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.serialization.json.Json

private val logger = KotlinLogging.logger {}

private const val GITHUB_ACCEPT = "application/vnd.github+json"
private const val GITHUB_API_VERSION_HEADER = "X-GitHub-Api-Version"
private const val GITHUB_API_VERSION = "2022-11-28"

/**
 * Reads the latest stable release of `Korurg/KMovie` from the public GitHub API.
 *
 * The client uses the routed [HttpClient], so the request follows the app's proxy
 * policy. Only the JAR built for the tag and `SHA256SUMS` are selected; release
 * notes are not fetched into the domain model.
 */
class GitHubReleaseClient(
    private val client: HttpClient,
    private val json: Json,
    private val baseUrl: String = DEFAULT_BASE_URL,
) {
    /** Returns the newest stable release, or throws [UpdateException] on any failure. */
    suspend fun latestRelease(): AvailableRelease {
        val url = "${baseUrl.trimEnd('/')}$LATEST_RELEASE_PATH"
        val body = runCatchingCancellable {
            client.get(url) {
                header(HttpHeaders.Accept, GITHUB_ACCEPT)
                header(GITHUB_API_VERSION_HEADER, GITHUB_API_VERSION)
            }.bodyAsText()
        }.getOrElse { error ->
            logger.warn(error) { "update: GitHub releases request failed" }
            throw UpdateException("GitHub releases request failed", error)
        }
        val release = runCatching { json.decodeFromString<GitHubReleaseDto>(body) }
            .onFailure { logger.error(it) { "update: cannot parse GitHub release response" } }
            .getOrElse { error -> throw UpdateException("Unexpected GitHub release response", error) }
        return release.toAvailableRelease() ?: invalidRelease()
    }

    private fun invalidRelease(): Nothing {
        logger.warn { "update: GitHub release is not a stable release with required assets" }
        throw UpdateException("GitHub release is not a stable release with required assets")
    }

    companion object {
        /** GitHub REST API root. */
        const val DEFAULT_BASE_URL = "https://api.github.com"

        /** Endpoint returning the latest stable release of the application repository. */
        const val LATEST_RELEASE_PATH = "/repos/Korurg/KMovie/releases/latest"
    }
}
