package com.github.korurg.unit.configuration

import com.github.korurg.configuration.ConfigMigration
import com.github.korurg.configuration.ConfigMigrator
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AiConfig
import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.configuration.model.AppPaths
import com.github.korurg.configuration.model.AppProfile
import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.FlareSolverrConfig
import com.github.korurg.configuration.model.FlareSolverrMode
import com.github.korurg.configuration.model.GeneralConfig
import com.github.korurg.configuration.model.IndexerPriorityConfig
import com.github.korurg.configuration.model.JackettConfig
import com.github.korurg.configuration.model.JevConfig
import com.github.korurg.configuration.model.LlmApiType
import com.github.korurg.configuration.model.LlmConfig
import com.github.korurg.configuration.model.LogLevel
import com.github.korurg.configuration.model.RecommendationConfig
import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.configuration.model.TorrServerConfig
import com.github.korurg.configuration.model.UpdateConfig
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.serialization.AppJson
import com.github.korurg.shared.video.VideoQuality
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * `config.json` must show the defaults without waiting for the user to edit
 * something, and an older file must gain newly added sections.
 */
class ConfigurationServiceTest {

    private val json = AppJson.file
    private val directory = Files.createTempDirectory("kmovie-config")
    private val path = directory.resolve("config.json")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `a fresh install writes the whole config with defaults`() {
        val service = ConfigurationService(json, path)

        assertTrue(Files.exists(path))
        val written = json.parseToJsonElement(path.readText()).jsonObject
        assertEquals(AppConfig.CURRENT_VERSION, written.getValue("version").jsonPrimitive.int)
        assertTrue(written.containsKey("jackettConfig"))
        assertTrue(written.containsKey("torrServerConfig"))
        val torr = written.getValue("torrServerConfig").jsonObject
        assertTrue(torr.containsKey("image"))
        assertTrue(torr.containsKey("deleteOlderThanDays"))
        assertEquals(
            TorrServerConfig.DEFAULT_DELETE_OLDER_THAN_DAYS,
            service.appConfig.torrServerConfig.deleteOlderThanDays,
        )
        val connections = service.appConfig.jackettConfig.ordered
        assertEquals(1, connections.size)
        assertTrue(connections.single() is DockerJackettConnection)
    }

    @Test
    fun `a fresh config uses the default passed for the profile`() {
        val service = ConfigurationService(json, path, AppProfile.DEV.defaultConfig())

        assertEquals(AppPaths(AppProfile.DEV.dataRoot), service.appConfig.paths)
        val written = json.parseToJsonElement(path.readText()).jsonObject
            .getValue("paths").jsonObject
            .getValue("root").jsonPrimitive.content
        assertEquals(AppProfile.DEV.dataRoot, written)
    }

    @Test
    fun `a corrupt profile config falls back to the profile defaults`() {
        Files.writeString(path, "{ not json")

        val service = ConfigurationService(json, path, AppProfile.DEV.defaultConfig())

        assertEquals(AppPaths(AppProfile.DEV.dataRoot), service.appConfig.paths)
        assertTrue(runCatching { json.parseToJsonElement(path.readText()) }.isSuccess)
    }

    @Test
    fun `recommendation speed limit and test url are written and survive a reload`() {
        val service = ConfigurationService(json, path)
        assertEquals(
            RecommendationConfig.DEFAULT_DOWNLOAD_SPEED_MBPS,
            service.appConfig.recommendationConfig.downloadSpeedMbps,
        )
        assertTrue(json.parseToJsonElement(path.readText()).jsonObject.containsKey("recommendationConfig"))

        service.save(
            appConfig = service.appConfig.copy(
                recommendationConfig = RecommendationConfig(
                    downloadSpeedMbps = 120,
                    speedTestUrl = "https://example.com/file",
                    preferredQuality = VideoQuality.P1080,
                ),
            ),
        )
        val reloaded = ConfigurationService(json, path)

        assertEquals(120, reloaded.appConfig.recommendationConfig.downloadSpeedMbps)
        assertEquals("https://example.com/file", reloaded.appConfig.recommendationConfig.speedTestUrl)
        assertEquals(VideoQuality.P1080, reloaded.appConfig.recommendationConfig.preferredQuality)
        assertEquals(VideoQuality.P1080, reloaded.appConfig.recommendationConfig.preferredQuality)
    }

    @Test
    fun `ai llm settings use defaults and survive a reload`() {
        val service = ConfigurationService(json, path)
        val defaultLlm = json.parseToJsonElement(path.readText()).jsonObject
            .getValue("aiConfig").jsonObject
            .getValue("llm").jsonObject
        assertEquals("", defaultLlm.getValue("provider").jsonPrimitive.content)
        assertEquals("completions", defaultLlm.getValue("apiType").jsonPrimitive.content)
        assertEquals("", defaultLlm.getValue("model").jsonPrimitive.content)
        assertEquals("", defaultLlm.getValue("address").jsonPrimitive.content)
        assertEquals("", defaultLlm.getValue("apiKey").jsonPrimitive.content)

        service.save(
            appConfig = service.appConfig.copy(
                aiConfig = AiConfig(
                    llm = LlmConfig(
                        provider = "OpenAI",
                        apiType = LlmApiType.RESPONSES,
                        model = "gpt-4.1",
                        address = "https://api.openai.com/v1",
                        apiKey = "secret",
                    ),
                ),
            ),
        )
        val reloaded = ConfigurationService(json, path)
        val savedLlm = reloaded.appConfig.aiConfig.llm

        assertEquals("OpenAI", savedLlm.provider)
        assertEquals(LlmApiType.RESPONSES, savedLlm.apiType)
        assertEquals("gpt-4.1", savedLlm.model)
        assertEquals("https://api.openai.com/v1", savedLlm.address)
        assertEquals("secret", savedLlm.apiKey)
        val written = json.parseToJsonElement(path.readText()).jsonObject
            .getValue("aiConfig").jsonObject
            .getValue("llm").jsonObject
            .getValue("apiType").jsonPrimitive.content
        assertEquals("responses", written)
    }

    @Test
    fun `ai jev settings use defaults and survive a reload`() {
        val service = ConfigurationService(json, path)
        val defaultJev = json.parseToJsonElement(path.readText()).jsonObject
            .getValue("aiConfig").jsonObject
            .getValue("jev").jsonObject
        assertEquals("", defaultJev.getValue("provider").jsonPrimitive.content)
        assertEquals("/decisions", defaultJev.getValue("apiType").jsonPrimitive.content)
        assertEquals("", defaultJev.getValue("model").jsonPrimitive.content)
        assertEquals("", defaultJev.getValue("address").jsonPrimitive.content)
        assertEquals("", defaultJev.getValue("apiKey").jsonPrimitive.content)

        service.save(
            appConfig = service.appConfig.copy(
                aiConfig = service.appConfig.aiConfig.copy(
                    jev = JevConfig(
                        provider = "JEV",
                        model = "jev-model",
                        address = "https://jev.local",
                        apiKey = "secret",
                    ),
                ),
            ),
        )
        val reloaded = ConfigurationService(json, path)
        val savedJev = reloaded.appConfig.aiConfig.jev

        assertEquals("JEV", savedJev.provider)
        assertEquals("/decisions", savedJev.apiType)
        assertEquals("jev-model", savedJev.model)
        assertEquals("https://jev.local", savedJev.address)
        assertEquals("secret", savedJev.apiKey)
        val written = json.parseToJsonElement(path.readText()).jsonObject
            .getValue("aiConfig").jsonObject
            .getValue("jev").jsonObject
            .getValue("apiType").jsonPrimitive.content
        assertEquals("/decisions", written)
    }

    @Test
    fun `update check on startup defaults to true and false survives a reload`() {
        val service = ConfigurationService(json, path)
        assertTrue(service.appConfig.updateConfig.checkOnStartup)
        assertTrue(json.parseToJsonElement(path.readText()).jsonObject.containsKey("updateConfig"))

        service.save(
            appConfig = service.appConfig.copy(
                updateConfig = UpdateConfig(checkOnStartup = false),
            ),
        )
        val reloaded = ConfigurationService(json, path)

        assertFalse(reloaded.appConfig.updateConfig.checkOnStartup)
    }

    @Test
    fun `a current config missing a section uses defaults without rewriting the file`() {
        Files.writeString(path, """{"version":1,"jackettConfig":{"connections":[]}}""")

        val service = ConfigurationService(json, path)

        assertEquals(TorrServerConfig.DEFAULT_PORT, service.appConfig.torrServerConfig.port)
        val stored = json.parseToJsonElement(path.readText()).jsonObject
        assertFalse(stored.containsKey("torrServerConfig"), "load does not rewrite a current config")
    }

    @Test
    fun `user values are preserved and not reset to defaults`() {
        val custom = AppConfig(torrServerConfig = TorrServerConfig(port = 9100, deleteOlderThanDays = 3))
        ConfigurationService(json, path).save(appConfig = custom)

        val reloaded = ConfigurationService(json, path).appConfig

        assertEquals(9100, reloaded.torrServerConfig.port)
        assertEquals(3, reloaded.torrServerConfig.deleteOlderThanDays)
    }

    @Test
    fun `the chosen language is written and survives a reload`() {
        val service = ConfigurationService(json, path)
        assertEquals(Language.EN, service.appConfig.generalConfig.language)

        service.save(appConfig = service.appConfig.copy(generalConfig = GeneralConfig(language = Language.RU)))
        val reloaded = ConfigurationService(json, path)

        assertEquals(Language.RU, reloaded.appConfig.generalConfig.language)
        // Stored by its language code, not by the enum constant's name.
        val written = json.parseToJsonElement(path.readText()).jsonObject
            .getValue("generalConfig").jsonObject
            .getValue("language").toString()
        assertEquals("\"ru\"", written)
    }

    @Test
    fun `a current config without general options falls back to English`() {
        Files.writeString(path, """{"version":1,"paths":{"root":"/data"}}""")

        val service = ConfigurationService(json, path)

        assertEquals(Language.EN, service.appConfig.generalConfig.language)
        assertEquals(LogLevel.INFO, service.appConfig.generalConfig.logLevel)
        assertEquals("/data", service.appConfig.paths.root)
    }

    @Test
    fun `the chosen log level is written and survives a reload`() {
        val service = ConfigurationService(json, path)
        assertEquals(LogLevel.INFO, service.appConfig.generalConfig.logLevel)

        service.save(
            appConfig = service.appConfig.copy(
                generalConfig = service.appConfig.generalConfig.copy(logLevel = LogLevel.DEBUG),
            ),
        )
        val reloaded = ConfigurationService(json, path)

        assertEquals(LogLevel.DEBUG, reloaded.appConfig.generalConfig.logLevel)
        val written = json.parseToJsonElement(path.readText()).jsonObject
            .getValue("generalConfig").jsonObject
            .getValue("logLevel").toString()
        assertEquals("\"debug\"", written)
    }

    @Test
    fun `a corrupt file falls back to defaults and is kept next to the original`() {
        Files.writeString(path, "{ not json")

        val service = ConfigurationService(json, path)

        assertEquals(TorrServerConfig.DEFAULT_PORT, service.appConfig.torrServerConfig.port)
        // The original bytes are not lost: a copy stays next to the repaired file.
        val backups = Files.list(directory).use { stream ->
            stream.filter { it.fileName.toString().startsWith("config.json.broken-") }.toList()
        }
        assertEquals(1, backups.size, "the corrupt file must be backed up")
        assertEquals("{ not json", Files.readString(backups.single()))
        // And the file itself is repaired, so the next start is clean.
        assertTrue(runCatching { json.parseToJsonElement(path.readText()) }.isSuccess)
    }

    @Test
    fun `an unversioned config is backed up and replaced with defaults`() {
        val original = """{"paths":{"root":"/old"},"jacketConfig":{}}"""
        Files.writeString(path, original)

        val service = ConfigurationService(json, path)

        assertEquals(AppPaths.DEFAULT_ROOT, service.appConfig.paths.root)
        val written = json.parseToJsonElement(path.readText()).jsonObject
        assertEquals(AppConfig.CURRENT_VERSION, written.getValue("version").jsonPrimitive.int)
        assertFalse(written.containsKey("jacketConfig"))
        val backup = backups("legacy").single()
        assertEquals(original, Files.readString(backup))
    }

    @Test
    fun `a future schema version is backed up and replaced with defaults`() {
        val original = """{"version":2,"paths":{"root":"/future"}}"""
        Files.writeString(path, original)

        val service = ConfigurationService(json, path)

        assertEquals(AppPaths.DEFAULT_ROOT, service.appConfig.paths.root)
        val written = json.parseToJsonElement(path.readText()).jsonObject
        assertEquals(AppConfig.CURRENT_VERSION, written.getValue("version").jsonPrimitive.int)
        val backup = backups("future").single()
        assertEquals(original, Files.readString(backup))
    }

    @Test
    fun `an older versioned config is migrated and written with the new version`() {
        val migrator = ConfigMigrator(
            currentVersion = 2,
            migrations = mapOf(
                1 to ConfigMigration { source ->
                    JsonObject(
                        source + ("updateConfig" to JsonObject(mapOf("checkOnStartup" to JsonPrimitive(false)))),
                    )
                },
            ),
        )
        val original = """{"version":1,"generalConfig":{"language":"ru"}}"""
        Files.writeString(path, original)

        val service = ConfigurationService(json, path, AppConfig(), migrator)

        assertEquals(Language.RU, service.appConfig.generalConfig.language)
        assertFalse(service.appConfig.updateConfig.checkOnStartup)
        val written = json.parseToJsonElement(path.readText()).jsonObject
        assertEquals(2, written.getValue("version").jsonPrimitive.int)
        val backup = backups("backup").single()
        assertEquals(original, Files.readString(backup))
    }

    @Test
    fun `docker connection list is written and reloaded in priority order`() {
        val service = ConfigurationService(json, path)
        val docker = DockerJackettConnection(id = "d1", port = 9200)
        val remote = RemoteJackettInstance(id = "r1", name = "Home", url = "https://j.example", apiKey = "k")
        service.save(
            appConfig = service.appConfig.copy(
                jackettConfig = JackettConfig(connections = listOf(remote, docker)),
            ),
        )

        val reloaded = ConfigurationService(json, path)

        val connections = reloaded.appConfig.jackettConfig.ordered
        assertEquals(listOf("r1", "d1"), connections.map { it.id })
        assertEquals(9200, (connections[1] as DockerJackettConnection).port)
    }

    @Test
    fun `docker connection proxy and indexer priority survive reload`() {
        val service = ConfigurationService(json, path)
        val connection = DockerJackettConnection(
            id = "d1",
            name = "Local",
            port = 9200,
            useProxy = true,
            proxyServerId = "proxy-1",
            flareSolverr = FlareSolverrConfig(enabled = true, mode = FlareSolverrMode.REMOTE),
            indexerPriority = IndexerPriorityConfig(enabled = true, batchSize = 4, order = listOf("1337x", "yts")),
        )
        service.save(
            appConfig = service.appConfig.copy(jackettConfig = JackettConfig(connections = listOf(connection))),
        )

        val ordered = ConfigurationService(json, path).appConfig.jackettConfig.ordered
        val reloaded = ordered.single() as DockerJackettConnection

        assertTrue(reloaded.useProxy)
        assertEquals("proxy-1", reloaded.proxyServerId)
        assertEquals(FlareSolverrMode.REMOTE, reloaded.flareSolverr.mode)
        assertTrue(reloaded.indexerPriority.enabled)
        assertEquals(4, reloaded.indexerPriority.batchSize)
        assertEquals(listOf("1337x", "yts"), reloaded.indexerPriority.order)
    }

    private fun backups(reason: String): List<Path> = Files.list(directory).use { stream ->
        stream.filter { it.fileName.toString().startsWith("config.json.$reason-") }.toList()
    }

    @Test
    fun `a write failure keeps the previous config in memory`() {
        val service = ConfigurationService(json, path)
        val before = service.appConfig
        // A directory where the target file should be makes the final move fail.
        Files.delete(path)
        Files.createDirectory(path)

        val result = service.save(appConfig = before.copy())

        assertTrue(result.isFailure)
        assertEquals(before, service.appConfig)
    }

    @Test
    fun `concurrent section updates keep both changes`() {
        val service = ConfigurationService(json, path)
        val threads = listOf(
            Thread {
                repeat(30) { index ->
                    service.updateSection { current ->
                        current.copy(tmdbConfig = current.tmdbConfig.copy(enabled = index % 2 == 0))
                    }
                }
            },
            Thread {
                repeat(30) { index ->
                    service.updateSection { current ->
                        current.copy(vlcConfig = current.vlcConfig.copy(executablePath = "/vlc/$index"))
                    }
                }
            },
        )
        threads.forEach { it.start() }
        threads.forEach { it.join() }

        val config = ConfigurationService(json, path).appConfig
        assertTrue(config.vlcConfig.executablePath.startsWith("/vlc/"))
        assertFalse(config.tmdbConfig.enabled, "the last TMDB toggle is even")
    }

    @Test
    fun `concurrent saves do not corrupt the file`() {
        val service = ConfigurationService(json, path)
        val appConfig = service.appConfig
        val threads = (1..8).map { index ->
            Thread {
                repeat(20) {
                    service.save(
                        appConfig = appConfig.copy(
                            paths = AppPaths(root = "/data/$index"),
                        ),
                    )
                }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }

        val written = json.parseToJsonElement(path.readText()).jsonObject
        assertTrue(written.containsKey("paths"), "the file stays valid JSON")
    }
}
