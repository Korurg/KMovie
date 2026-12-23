package com.github.korurg.configuration

import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.configuration.model.AppPaths
import com.github.korurg.configuration.model.AppProfile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermission
import java.time.Instant

private val logger = KotlinLogging.logger {}

/**
 * Loads and stores the app configuration.
 *
 * Path layout: the config file lives at `<root>/config.json`, and the database and
 * the caches are stored relative to `AppConfig.paths.root`. [configPath] may be given
 * explicitly (tests, a portable install); otherwise it defaults to the root from
 * `AppPaths.DEFAULT_ROOT`. [defaultConfig] supplies the config for a missing or
 * undecodable file, so a profile can start with its own data root.
 *
 * The file carries a schema `version` at the top level. A config written by an older
 * versioned build is brought up to [ConfigMigrator.currentVersion] on load and written
 * back after its original is copied aside. A config without a version (legacy), a
 * config from a newer build, or a config that cannot be migrated or decoded is copied
 * aside (`config.json.<reason>-<ts>`) before defaults are written.
 *
 * Writes go through a temporary file in the same directory and an atomic move, so a
 * crash mid-write cannot leave a truncated config behind. The file carries a TMDB key
 * and proxy passwords, so an unreadable file is left alone and the previous in-memory
 * config is kept.
 */
class ConfigurationService(
    /** JSON serializer. */
    val json: Json,
    val configPath: Path = defaultConfigPath(),
    /** Config written on a fresh install or after a broken file is backed up. */
    private val defaultConfig: AppConfig = AppConfig(),
    /** Applies schema migrations to a stored config before it is decoded. */
    private val migrator: ConfigMigrator = ConfigMigrator(),
) {
    /** Last config known to be good; replaced only after a successful write. */
    @Volatile
    var appConfig: AppConfig = defaultConfig
        private set

    private val configState = MutableStateFlow(appConfig)

    /** Read-only stream of the current configuration. */
    val config: StateFlow<AppConfig> = configState.asStateFlow()

    init {
        appConfig = loadOrCreateDefault(configPath)
        configState.value = appConfig
    }

    /** Data root, from which the database and the caches are resolved. */
    val paths: AppPaths
        get() = appConfig.paths

    /**
     * Reads [path], creating a default file when it does not exist.
     *
     * A supported config is decoded as is; an older versioned one is migrated and
     * persisted with a backup; a legacy, future, or undecodable one is backed up
     * before defaults replace it. An unreadable file is left alone.
     */
    @Synchronized
    fun loadOrCreateDefault(path: Path = configPath): AppConfig {
        if (!Files.exists(path)) {
            return persist(path, defaultConfig)
        }
        val text = try {
            Files.readString(path)
        } catch (e: IOException) {
            logger.error(e) { "configuration: cannot read $path, keeping the current config" }
            return appConfig
        }
        val raw = try {
            json.parseToJsonElement(text) as? JsonObject
        } catch (e: SerializationException) {
            logger.error(e) { "configuration: cannot parse $path" }
            return replaceWithDefaults(path, "broken")
        }
        if (raw == null) {
            logger.error { "configuration: $path is not a JSON object" }
            return replaceWithDefaults(path, "broken")
        }
        val version = migrator.versionOf(raw)
        if (version == null) {
            logger.warn { "configuration: $path has no schema version; backing it up and writing defaults" }
            return replaceWithDefaults(path, "legacy")
        }
        if (version > migrator.currentVersion) {
            logger.warn {
                "configuration: $path has schema version $version newer than ${migrator.currentVersion}; " +
                    "backing it up and writing defaults"
            }
            return replaceWithDefaults(path, "future")
        }
        if (version < migrator.currentVersion) {
            val migrated = runCatching { migrator.migrate(raw) }
                .onFailure { logger.error(it) { "configuration: cannot migrate $path from version $version" } }
                .getOrNull()
                ?: return replaceWithDefaults(path, "broken")
            val migratedConfig = decode(path, migrated) ?: return replaceWithDefaults(path, "broken")
            val backup = backupCopy(path, "backup")
            logger.info {
                "configuration: migrated $path from version $version to ${migrator.currentVersion}" +
                    backup?.let { "; previous file kept at $it" }.orEmpty()
            }
            return persist(path, migratedConfig)
        }
        val loaded = decode(path, raw) ?: return replaceWithDefaults(path, "broken")
        return loaded.also {
            appConfig = it
            configState.value = it
        }
    }

    @Synchronized
    fun save(path: Path = this.configPath, appConfig: AppConfig): Result<Unit> = adopt(path, appConfig)

    /**
     * Applies [transform] to the current config and persists the result atomically.
     *
     * The transform runs under the same lock as the write, so concurrent updates of
     * different sections read the latest stored config instead of overwriting each
     * other. A failed write leaves the previous config in memory and is reported.
     */
    @Synchronized
    fun updateSection(transform: (AppConfig) -> AppConfig): Result<Unit> = adopt(configPath, transform(appConfig))

    private fun decode(path: Path, raw: JsonObject): AppConfig? = try {
        json.decodeFromJsonElement(AppConfig.serializer(), raw)
    } catch (e: SerializationException) {
        logger.error(e) { "configuration: cannot decode $path" }
        null
    }

    private fun replaceWithDefaults(path: Path, reason: String): AppConfig {
        val backup = backupCopy(path, reason)
        if (backup != null) {
            logger.warn { "configuration: $path backed up to $backup before writing defaults" }
        }
        return persist(path, defaultConfig)
    }

    /**
     * Writes through a sibling temporary file and an atomic move.
     *
     * `ATOMIC_MOVE` replaces the target in one file-system step on every platform the
     * app supports, so a half-written file is never the one the next start reads. The
     * file carries the proxy password, so on POSIX it is made owner-only.
     */
    private fun adopt(path: Path, appConfig: AppConfig): Result<Unit> {
        val result = write(path, appConfig)
        if (result.isSuccess) {
            this.appConfig = appConfig
            configState.value = appConfig
        }
        return result
    }

    private fun persist(path: Path, appConfig: AppConfig): AppConfig {
        val result = adopt(path, appConfig)
        return if (result.isSuccess) appConfig else this.appConfig
    }

    private fun write(path: Path, appConfig: AppConfig): Result<Unit> {
        val encoded = runCatching {
            json.encodeToString(AppConfig.serializer(), appConfig)
        }.getOrElse {
            logger.error(it) { "configuration: cannot encode the config" }
            return Result.failure(it)
        }
        val temp = path.resolveSibling("${path.fileName}.tmp")
        try {
            path.parent?.let { Files.createDirectories(it) }
            Files.writeString(temp, encoded)
            restrictPermissions(temp)
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (e: IOException) {
            logger.error(e) { "configuration: cannot write $path" }
            runCatching { Files.deleteIfExists(temp) }
                .onFailure { deleteError -> logger.error(deleteError) { "configuration: cannot delete $temp" } }
            return Result.failure(e)
        }
        return Result.success(Unit)
    }

    /** A copy of the file next to the original; never overwritten. */
    private fun backupCopy(path: Path, reason: String): Path? = runCatching {
        val stamp = Instant.now().toString().replace(':', '-')
        val backup = path.resolveSibling("${path.fileName}.$reason-$stamp")
        Files.copy(path, backup, StandardCopyOption.COPY_ATTRIBUTES)
        backup
    }.onFailure { logger.error(it) { "configuration: cannot back up $path" } }
        .getOrNull()

    private fun restrictPermissions(path: Path) {
        runCatching {
            Files.setPosixFilePermissions(
                path,
                setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
            )
        }.onFailure { logger.error(it) { "configuration: cannot restrict permissions of $path" } }
    }

    companion object {
        /** `<profile data root>/config.json`, e.g. `~/.kmovie/config.json` or `~/.kmovie-dev/config.json`. */
        fun defaultConfigPath(profile: AppProfile = AppProfile.MAIN): Path =
            Path.of(AppPaths.expandHome(profile.dataRoot), CONFIG_FILE_NAME)

        /** Config file name. */
        const val CONFIG_FILE_NAME = "config.json"

        /** Default database file name, resolved relative to the data root. */
        const val DATABASE_FILE_NAME = "kmovie.db"
    }
}
