package com.github.korurg.configuration

import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.configuration.model.AppPaths
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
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
 * `AppPaths.DEFAULT_ROOT`.
 *
 * The file is always written with every section expanded, not only after the user
 * edits something: a fresh install gets a readable file with all defaults, and a
 * config written by an older version is rewritten with any newly added sections on
 * the next start, so the user can find and edit them.
 *
 * The file holds a TMDB key and proxy passwords, so a bad read never destroys it:
 * - a missing file is created from defaults;
 * - a file that cannot be read (permissions, disk) is left alone and the previous
 *   in-memory config is kept;
 * - a file that does not decode is copied aside (`config.json.broken-<ts>`) before
 *   defaults are written over it.
 *
 * Writes go through a temporary file in the same directory and an atomic move, so a
 * crash mid-write cannot leave a truncated config behind. Fields this version does
 * not know (written by a newer build) are carried across the rewrite.
 */
class ConfigurationService(
    /** JSON serializer. */
    val json: Json,
    val configPath: Path = defaultConfigPath(),
) {
    /** Last config known to be good; replaced only after a successful write. */
    @Volatile
    var appConfig: AppConfig = AppConfig()
        private set

    private val configState = MutableStateFlow(appConfig)

    /** Read-only stream of the current configuration. */
    val config: StateFlow<AppConfig> = configState.asStateFlow()

    /** Top-level fields the loaded file carried but this version does not declare. */
    @Volatile
    private var unknownFields: JsonObject = JsonObject(emptyMap())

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
     * An unreadable or undecodable file is never silently overwritten with defaults:
     * an unreadable one is left alone, an undecodable one is backed up first.
     */
    @Synchronized
    fun loadOrCreateDefault(path: Path = configPath): AppConfig {
        if (!Files.exists(path)) {
            val defaults = AppConfig().copy(jackettConfig = AppConfig().jackettConfig.normalized())
            return persist(path, defaults)
        }
        val text = try {
            Files.readString(path)
        } catch (e: IOException) {
            logger.error(e) { "configuration: cannot read $path, keeping the current config" }
            return appConfig
        }
        val loaded = try {
            json.decodeFromString<AppConfig>(text)
        } catch (e: SerializationException) {
            logger.error(e) { "configuration: cannot decode $path" }
            logger.error { "configuration: the original was kept at ${brokenCopy(path)}" }
            return persist(path, AppConfig().copy(jackettConfig = AppConfig().jackettConfig.normalized()))
        }.let { config -> config.copy(jackettConfig = config.jackettConfig.normalized()) }
        // Rewrite when the file predates a section: serialization fills defaults for
        // missing keys in memory, but the file itself should show them too. Fields of
        // a newer version that this one does not declare are kept by [persist].
        val needsRewrite = runCatching {
            json.parseToJsonElement(text) !=
                json.parseToJsonElement(json.encodeToString(AppConfig.serializer(), loaded))
        }.onFailure { logger.error(it) { "configuration: cannot compare $path with the current schema" } }
            .getOrDefault(false)
        unknownFields = runCatching { unknownOf(json.parseToJsonElement(text).jsonObject, loaded) }
            .onFailure { logger.error(it) { "configuration: cannot read unknown fields of $path" } }
            .getOrDefault(JsonObject(emptyMap()))
        return if (needsRewrite) {
            persist(path, loaded)
        } else {
            loaded.also {
                appConfig = it
                configState.value = it
            }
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
            json.encodeToJsonElement(AppConfig.serializer(), appConfig).jsonObject
        }.getOrElse {
            logger.error(it) { "configuration: cannot encode the config" }
            return Result.failure(it)
        }
        // Unknown top-level fields survive a normalization rewrite and every save.
        val merged = JsonObject(encoded + unknownFields)
        val temp = path.resolveSibling("${path.fileName}.tmp")
        try {
            path.parent?.let { Files.createDirectories(it) }
            Files.writeString(temp, json.encodeToString(JsonElement.serializer(), merged))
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

    /**
     * Top-level keys of [stored] that this version's [loaded] config does not declare.
     *
     * Only the top level is compared: an unknown nested key would mean a section this
     * version knows nothing about, which is out of scope for a plain forward-compatible
     * file.
     */
    private fun unknownOf(stored: JsonObject, loaded: AppConfig): JsonObject {
        val known = json.encodeToJsonElement(AppConfig.serializer(), loaded).jsonObject
        // An old spelling that `@JsonNames` still reads is not an unknown field: it
        // was folded into the current one and must not be written back forever.
        val aliases = setOf("jacketConfig")
        return JsonObject(stored.filterKeys { it !in known && it !in aliases })
    }

    /** A copy of an undecodable file next to the original; never overwritten. */
    private fun brokenCopy(path: Path): Path? = runCatching {
        val stamp = Instant.now().toString().replace(':', '-')
        val backup = path.resolveSibling("${path.fileName}.broken-$stamp")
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
        /** `<data root>/config.json`, e.g. `~/.kmovie/config.json`. */
        fun defaultConfigPath(): Path = Path.of(AppPaths.expandHome(AppPaths.DEFAULT_ROOT), CONFIG_FILE_NAME)

        /** Config file name. */
        const val CONFIG_FILE_NAME = "config.json"

        /** Default database file name, resolved relative to the data root. */
        const val DATABASE_FILE_NAME = "kmovie.db"
    }
}
