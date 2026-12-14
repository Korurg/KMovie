package com.github.korurg.feature.tmdb

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.configuration.model.AppPaths
import com.github.korurg.configuration.model.TmdbConfig
import com.github.korurg.feature.tmdb.posters.PosterCacheRules
import com.github.korurg.feature.tmdb.posters.TmdbPosterCache
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.Dns
import java.net.InetAddress
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The poster cache with TMDB unreachable.
 *
 * A client whose DNS points at loopback is offline on purpose: the cache must serve a
 * fresh file without the network and must keep serving a stale one when the download
 * fails, so the continue-watching rail keeps its posters with TMDB down.
 */
class TmdbPosterCacheTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val directory = Files.createTempDirectory("kmovie-poster-cache")
    private val configuration = configuration(apiKey = "test-key")
    private val client = offlineClient()
    private val cache = TmdbPosterCache(client, configuration)
    private val disabledCache = TmdbPosterCache(client, configuration(apiKey = "", file = "disabled.json"))

    @AfterTest
    fun cleanUp() {
        client.close()
        directory.toFile().deleteRecursively()
    }

    private fun configuration(apiKey: String, file: String = "config.json"): ConfigurationService {
        val path = directory.resolve(file)
        Files.writeString(
            path,
            json.encodeToString(
                AppConfig.serializer(),
                AppConfig(
                    paths = AppPaths(root = directory.toString()),
                    tmdbConfig = TmdbConfig(apiKey = apiKey),
                ),
            ),
        )
        return ConfigurationService(json, path)
    }

    /** An engine that never reaches the network: every name resolves to loopback. */
    private fun offlineClient(): HttpClient = HttpClient(OkHttp) {
        engine { dns = Dns { listOf(InetAddress.getLoopbackAddress()) } }
    }

    private fun writeCacheFile(imagePath: String, ageMillis: Long): Path {
        val file = directory.resolve("tmdb/posters").resolve(PosterCacheRules.fileName(imagePath, "w342"))
        Files.createDirectories(file.parent)
        Files.write(file, byteArrayOf(1, 2, 3))
        Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis() - ageMillis))
        return file
    }

    @Test
    fun `a fresh cached poster is served without the network`() = runBlocking {
        val file = writeCacheFile("/fresh.jpg", ageMillis = 0)

        assertEquals(file, cache.file("/fresh.jpg"))
    }

    @Test
    fun `a stale cached poster survives a failed download`() = runBlocking {
        val file = writeCacheFile("/stale.jpg", ageMillis = PosterCacheRules.MAX_AGE_MILLIS + 1)
        val modifiedAt = Files.getLastModifiedTime(file).toMillis()

        assertEquals(file, cache.file("/stale.jpg"))
        // The failed download does not touch the age, so the next online visit retries.
        assertEquals(modifiedAt, Files.getLastModifiedTime(file).toMillis())
    }

    @Test
    fun `a poster that was never cached and cannot be fetched answers null`() = runBlocking {
        assertNull(cache.file("/missing.jpg"))
    }

    @Test
    fun `a switched-off integration serves the cache and never downloads`() = runBlocking {
        val stale = writeCacheFile("/stale.jpg", ageMillis = PosterCacheRules.MAX_AGE_MILLIS + 1)

        assertEquals(stale, disabledCache.file("/stale.jpg"))
        assertNull(disabledCache.file("/missing.jpg"))
    }
}
