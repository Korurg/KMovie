package com.github.korurg.proxy

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.data.AppConfig
import com.github.korurg.configuration.data.JackettConfig
import com.github.korurg.configuration.data.ProxyConfig
import com.github.korurg.configuration.data.ProxyMode
import com.github.korurg.configuration.data.ProxyServer
import com.github.korurg.configuration.data.RemoteJackettInstance
import com.github.korurg.configuration.data.TmdbConfig
import com.github.korurg.proxy.domain.Route
import kotlinx.serialization.json.Json
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * What the availability panel lists, and that it follows the config.
 *
 * The promise is "every address the app uses shows up, including a Jackett instance the
 * user just typed, and the local ones are marked".
 */
class ProbeTargetsTest {

    private val directory = Files.createTempDirectory("kmovie-probe")
    private val json = Json { ignoreUnknownKeys = true }

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    private fun configuration(config: AppConfig): ConfigurationService {
        val path = directory.resolve("config.json")
        Files.writeString(path, json.encodeToString(AppConfig.serializer(), config))
        return ConfigurationService(json, path)
    }

    @Test
    fun `tmdb addresses appear when the integration is on`() {
        val service = configuration(AppConfig(tmdbConfig = TmdbConfig(enabled = true, apiKey = "key")))

        val targets = ProbeTargets.from(
            service.appConfig.tmdbConfig,
            emptyList(),
            service.appConfig.torrServerConfig.port,
        )

        assertTrue(targets.any { it.host == "api.themoviedb.org" })
        assertTrue(targets.any { it.host == "image.tmdb.org" })
    }

    @Test
    fun `a disabled tmdb is not listed`() {
        val service = configuration(AppConfig(tmdbConfig = TmdbConfig(enabled = false)))

        val targets = ProbeTargets.from(service.appConfig.tmdbConfig, emptyList(), 8090)

        assertFalse(targets.any { it.host == "api.themoviedb.org" })
    }

    @Test
    fun `every configured jackett instance is listed once`() {
        val service = configuration(
            AppConfig(
                jacketConfig = JackettConfig(
                    remoteJackettInstance = RemoteJackettInstance("http://localhost:9117", "key"),
                    remoteJackettInstances = listOf(
                        RemoteJackettInstance("http://localhost:9117", "key"),
                        RemoteJackettInstance("https://jackett.example.com/", "key"),
                    ),
                )
            )
        )

        val targets = ProbeTargets.from(service.appConfig.tmdbConfig, listOf(
            "http://localhost:9117",
            "http://localhost:9117/",
            "https://jackett.example.com/",
        ), 8090)

        assertEquals(2, targets.count { it.label.startsWith("Jackett") })
    }

    @Test
    fun `torrserver is listed and marked local`() {
        val targets = ProbeTargets.from(TmdbConfig(), emptyList(), 8090)

        val torrServer = targets.single { it.label == "TorrServer" }
        assertTrue(torrServer.local)
        assertEquals("http://127.0.0.1:8090/echo", torrServer.url)
    }

    @Test
    fun `a jackett instance behind a private address stays direct`() {
        val classifier = HostClassifier()
        val targets = ProbeTargets.from(TmdbConfig(), listOf("http://192.168.1.5:9117"), 8090)

        val jackett = targets.single { it.label.startsWith("Jackett") }
        assertTrue(classifier.ruleFor(jackett.host).isDirect)
    }
}
