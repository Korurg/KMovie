package com.github.korurg.unit.feature.update.client

import com.github.korurg.feature.update.client.GitHubReleaseClient
import com.github.korurg.feature.update.domain.AppVersion
import com.github.korurg.feature.update.exception.UpdateException
import com.github.korurg.shared.serialization.AppJson
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

private const val JAR_URL = "https://github.com/Korurg/KMovie/releases/download/v1.2.3/kmovie-1.2.3.jar"
private const val CHECKSUMS_URL = "https://github.com/Korurg/KMovie/releases/download/v1.2.3/SHA256SUMS"

class GitHubReleaseClientTest {

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val client = HttpClient(OkHttp) { expectSuccess = true }
    private val github = GitHubReleaseClient(client, AppJson.network, baseUrl())

    @AfterTest
    fun cleanUp() {
        client.close()
        server.stop(0)
    }

    private fun baseUrl(): String = "http://127.0.0.1:${server.address.port}"

    private fun startServer(body: String, status: Int = 200, inspect: (HttpExchange) -> Unit = {}) {
        server.createContext("/") { exchange ->
            inspect(exchange)
            val bytes = body.toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    private fun releaseJson(
        tag: String = "v1.2.3",
        prerelease: Boolean = false,
        draft: Boolean = false,
        assets: List<Pair<String, String>> = listOf(
            "kmovie-1.1.0.jar" to "https://example.test/kmovie-1.1.0.jar",
            "SHA256SUMS" to CHECKSUMS_URL,
            "kmovie-1.2.3.jar" to JAR_URL,
        ),
    ): String {
        val assetsJson = assets.joinToString(",") { (name, url) ->
            """{"name":"$name","browser_download_url":"$url"}"""
        }
        return """{"tag_name":"$tag","prerelease":$prerelease,"draft":$draft,"assets":[$assetsJson]}"""
    }

    @Test
    fun `requests the latest release with GitHub headers and selects matching assets`() = runBlocking {
        var path: String? = null
        var method: String? = null
        var accept: String? = null
        var apiVersion: String? = null
        startServer(body = releaseJson()) { exchange ->
            path = exchange.requestURI.path
            method = exchange.requestMethod
            accept = exchange.requestHeaders.getFirst("Accept")
            apiVersion = exchange.requestHeaders.getFirst("X-GitHub-Api-Version")
        }

        val release = github.latestRelease()

        assertEquals("/repos/Korurg/KMovie/releases/latest", path)
        assertEquals("GET", method)
        assertEquals("application/vnd.github+json", accept)
        assertEquals("2022-11-28", apiVersion)
        assertEquals(AppVersion.parse("1.2.3"), release.version)
        assertEquals(JAR_URL, release.jarUrl)
        assertEquals(CHECKSUMS_URL, release.checksumsUrl)
    }

    @Test
    fun `a prerelease response is rejected`() = runBlocking {
        startServer(body = releaseJson(prerelease = true))

        assertFailsWith<UpdateException> { github.latestRelease() }
    }

    @Test
    fun `a draft response is rejected`() = runBlocking {
        startServer(body = releaseJson(draft = true))

        assertFailsWith<UpdateException> { github.latestRelease() }
    }

    @Test
    fun `a tag that is not stable vX Y Z is rejected`() = runBlocking {
        startServer(body = releaseJson(tag = "nightly-2026-12-22"))

        assertFailsWith<UpdateException> { github.latestRelease() }
    }

    @Test
    fun `a release without the matching jar asset is rejected`() = runBlocking {
        startServer(body = releaseJson(assets = listOf("SHA256SUMS" to CHECKSUMS_URL)))

        assertFailsWith<UpdateException> { github.latestRelease() }
    }

    @Test
    fun `a release without SHA256SUMS is rejected`() = runBlocking {
        startServer(body = releaseJson(assets = listOf("kmovie-1.2.3.jar" to JAR_URL)))

        assertFailsWith<UpdateException> { github.latestRelease() }
    }

    @Test
    fun `an HTTP error becomes an update exception`() = runBlocking {
        startServer(body = """{"message":"Not Found"}""", status = 404)

        assertFailsWith<UpdateException> { github.latestRelease() }
    }

    @Test
    fun `invalid response body becomes an update exception`() = runBlocking {
        startServer(body = "not json")

        assertFailsWith<UpdateException> { github.latestRelease() }
    }
}
