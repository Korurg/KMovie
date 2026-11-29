package com.github.korurg.configuration

import com.github.korurg.configuration.data.AppConfig
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

/**
 * Loads and stores `config.json`.
 *
 * The file is always written with every section expanded, not only after the user
 * edits something: a fresh install gets a readable file with all defaults, and a
 * config written by an older version is rewritten with any newly added sections on
 * the next start, so the user can find and edit them.
 */
class ConfigurationService(
    val json: Json,
    val configurationPath: Path,
) {
    var appConfig: AppConfig = loadOrCreateDefault(configurationPath)

    fun loadOrCreateDefault(configurationPath: Path): AppConfig {
        if (!Files.exists(configurationPath)) {
            return persist(configurationPath, AppConfig())
        }
        val loaded = runCatching { json.decodeFromString<AppConfig>(Files.readString(configurationPath)) }
            .getOrElse { return persist(configurationPath, AppConfig()) }
        // Rewrite when the file predates a section: serialization fills defaults for
        // missing keys in memory, but the file itself should show them too.
        val needsRewrite = runCatching {
            val onDisk = json.parseToJsonElement(Files.readString(configurationPath))
            val expected = json.parseToJsonElement(json.encodeToString(AppConfig.serializer(), loaded))
            onDisk != expected
        }.getOrDefault(false)
        return if (needsRewrite) persist(configurationPath, loaded) else loaded
    }

    fun save(configurationPath: Path = this.configurationPath, appConfig: AppConfig) {
        persist(configurationPath, appConfig)
    }

    private fun persist(configurationPath: Path, appConfig: AppConfig): AppConfig {
        configurationPath.parent?.let { Files.createDirectories(it) }
        Files.writeString(configurationPath, json.encodeToString(AppConfig.serializer(), appConfig))
        this.appConfig = appConfig
        return appConfig
    }
}
