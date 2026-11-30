package com.github.korurg.configuration

import com.github.korurg.configuration.data.AppConfig
import com.github.korurg.configuration.data.AppPaths
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

/**
 * Loads and stores the app configuration.
 *
 * Path layout: the config file lives at `<root>/config.json`, and the database and
 * the caches are stored relative to `AppConfig.paths.root`. [configPath] may be given
 * explicitly (tests, a portable install); otherwise it defaults to the root from
 * `AppPaths.DEFAULT_ROOT`.
 *
 * The file is always written with every section expanded, not only after the user
 * edits something: a fresh install gets a readable file with all defaults, and a
 * config written by an older version is rewritten with any newly added sections on
 * the next start, so the user can find and edit them.
 */
class ConfigurationService(
    val json: Json,
    val configPath: Path = defaultConfigPath(),
) {
    var appConfig: AppConfig = loadOrCreateDefault(configPath)
        private set

    /** Data root, from which the database and the caches are resolved. */
    val paths: AppPaths
        get() = appConfig.paths

    /** Directory of the config file: the data root unless [configPath] is elsewhere. */
    fun dataRoot(): Path = paths.rootPath()

    fun loadOrCreateDefault(path: Path = configPath): AppConfig {
        if (!Files.exists(path)) {
            return persist(path, AppConfig())
        }
        val loaded = runCatching { json.decodeFromString<AppConfig>(Files.readString(path)) }
            .getOrElse { return persist(path, AppConfig()) }
        // Rewrite when the file predates a section: serialization fills defaults for
        // missing keys in memory, but the file itself should show them too.
        val needsRewrite = runCatching {
            val onDisk = json.parseToJsonElement(Files.readString(path))
            val expected = json.parseToJsonElement(json.encodeToString(AppConfig.serializer(), loaded))
            onDisk != expected
        }.getOrDefault(false)
        return if (needsRewrite) persist(path, loaded) else loaded
    }

    fun save(path: Path = this.configPath, appConfig: AppConfig) {
        persist(path, appConfig)
    }

    private fun persist(path: Path, appConfig: AppConfig): AppConfig {
        path.parent?.let { Files.createDirectories(it) }
        Files.writeString(path, json.encodeToString(AppConfig.serializer(), appConfig))
        this.appConfig = appConfig
        return appConfig
    }

    companion object {
        /** `<data root>/config.json`, e.g. `~/.kmovie/config.json`. */
        fun defaultConfigPath(): Path = Path.of(AppPaths.expandHome(AppPaths.DEFAULT_ROOT), CONFIG_FILE_NAME)

        const val CONFIG_FILE_NAME = "config.json"

        /** Default database file name, resolved relative to the data root. */
        const val DATABASE_FILE_NAME = "kmovie.db"
    }
}
