package configuration

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.data.AppConfig
import com.github.korurg.configuration.data.GeneralConfig
import com.github.korurg.configuration.data.TorrServerConfig
import com.github.korurg.shared.language.Language
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.nio.file.Files
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `config.json` must show the defaults without waiting for the user to edit
 * something, and an older file must gain newly added sections.
 */
class ConfigurationServiceTest {

    private val json = Json { prettyPrint = true; encodeDefaults = true; ignoreUnknownKeys = true }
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
        assertTrue(written.containsKey("jacketConfig"))
        assertTrue(written.containsKey("torrServerConfig"))
        val torr = written.getValue("torrServerConfig").jsonObject
        assertTrue(torr.containsKey("image"))
        assertTrue(torr.containsKey("deleteOlderThanDays"))
        assertEquals(
            TorrServerConfig.DEFAULT_DELETE_OLDER_THAN_DAYS,
            service.appConfig.torrServerConfig.deleteOlderThanDays,
        )
    }

    @Test
    fun `a section missing from an older file is added on load`() {
        // Simulates a config written before TorrServer support existed.
        Files.writeString(path, """{"jacketConfig":{"remoteJackettInstances":[]}}""")

        val service = ConfigurationService(json, path)

        val written = json.parseToJsonElement(path.readText()).jsonObject
        assertTrue(written.containsKey("torrServerConfig"), "torrServerConfig must be written back")
        assertEquals(TorrServerConfig.DEFAULT_PORT, service.appConfig.torrServerConfig.port)
        // The old data survives the rewrite.
        assertTrue(written.containsKey("jacketConfig"))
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
    fun `a config without general options falls back to English`() {
        Files.writeString(path, """{"paths":{"root":"/data"}}""")

        val service = ConfigurationService(json, path)

        assertEquals(Language.EN, service.appConfig.generalConfig.language)
        assertTrue(json.parseToJsonElement(path.readText()).jsonObject.containsKey("generalConfig"))
    }

    @Test
    fun `a corrupt file falls back to defaults instead of crashing`() {
        Files.writeString(path, "{ not json")

        val service = ConfigurationService(json, path)

        assertEquals(TorrServerConfig.DEFAULT_PORT, service.appConfig.torrServerConfig.port)
        // And the file is repaired, so the next start is clean.
        assertTrue(runCatching { json.parseToJsonElement(path.readText()) }.isSuccess)
    }
}
