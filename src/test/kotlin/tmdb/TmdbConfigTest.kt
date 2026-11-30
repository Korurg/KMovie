package tmdb

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.data.AppConfig
import com.github.korurg.configuration.data.TmdbConfig
import kotlinx.serialization.json.Json
import java.nio.file.Files
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The TMDB section of `config.json`: it must appear with defaults on a fresh install,
 * be added to an older file, and the "configured" flag must require both a switched-on
 * integration and a key.
 */
class TmdbConfigTest {

    private val json = Json { prettyPrint = true; encodeDefaults = true; ignoreUnknownKeys = true }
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
        assertEquals(60L, TmdbConfig.POSTER_MAX_AGE_DAYS)
    }

    @Test
    fun `an older config gains the tmdb section`() {
        Files.writeString(path, """{"jacketConfig":{"remoteJackettInstances":[]}}""")

        val service = ConfigurationService(json, path)

        assertTrue(path.readText().contains("tmdbConfig"), "tmdbConfig must be written back")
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
                )
            )
        )

        val reloaded = ConfigurationService(json, path).appConfig.tmdbConfig

        assertEquals("secret-key", reloaded.apiKey)
        assertEquals(128L * 1024 * 1024, reloaded.posterCacheLimitBytes)
        assertEquals("~/posters", reloaded.posterCachePath)
        assertTrue(reloaded.configured)
    }
}
