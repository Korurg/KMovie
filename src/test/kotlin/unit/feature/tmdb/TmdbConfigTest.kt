package com.github.korurg.unit.feature.tmdb

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.configuration.model.TmdbConfig
import com.github.korurg.shared.serialization.AppJson
import java.nio.file.Files
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The TMDB section of `config.json`: it must appear with defaults on a fresh install,
 * fall back to defaults when absent, and the "configured" flag must require both a
 * switched-on integration and a key.
 */
class TmdbConfigTest {

    private val json = AppJson.file
    private val directory = Files.createTempDirectory("kmovie-tmdb-config")
    private val path = directory.resolve("config.json")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `a fresh install writes the tmdb section with defaults`() {
        val service = ConfigurationService(json, path)

        assertTrue(path.readText().contains("tmdbConfig"))
        assertEquals(
            TmdbConfig.DEFAULT_POSTER_CACHE_LIMIT_BYTES,
            service.appConfig.tmdbConfig.posterCacheLimitBytes,
        )
    }

    @Test
    fun `a current config without the tmdb section uses its defaults`() {
        Files.writeString(path, """{"version":1,"jackettConfig":{"connections":[]}}""")

        val service = ConfigurationService(json, path)

        assertEquals(
            TmdbConfig.DEFAULT_POSTER_CACHE_LIMIT_BYTES,
            service.appConfig.tmdbConfig.posterCacheLimitBytes,
        )
        assertFalse(service.appConfig.tmdbConfig.configured)
    }

    @Test
    fun `configured requires a key and an enabled switch`() {
        assertFalse(TmdbConfig().configured)
        assertTrue(TmdbConfig(apiKey = "abc").configured)
        assertFalse(TmdbConfig(enabled = false, apiKey = "abc").configured)
    }

    @Test
    fun `the key and the cache limit survive a save and reload`() {
        val service = ConfigurationService(json, path)
        service.save(
            appConfig = AppConfig(
                tmdbConfig = TmdbConfig(
                    apiKey = "secret-key",
                    posterCacheLimitBytes = 128L * 1024 * 1024,
                    posterCachePath = "~/posters",
                ),
            ),
        )

        val reloaded = ConfigurationService(json, path).appConfig.tmdbConfig

        assertEquals("secret-key", reloaded.apiKey)
        assertEquals(128L * 1024 * 1024, reloaded.posterCacheLimitBytes)
        assertEquals("~/posters", reloaded.posterCachePath)
        assertTrue(reloaded.configured)
    }
}
