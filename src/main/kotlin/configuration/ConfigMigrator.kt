package com.github.korurg.configuration

import com.github.korurg.configuration.model.AppConfig
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * Brings a stored `config.json` object to [currentVersion] by applying migrations in order.
 *
 * Each key in [migrations] is the version being upgraded; the value produces that version + 1.
 * The config's own `version` field is read before it becomes an [AppConfig], so the object can
 * be transformed before it is decoded.
 */
class ConfigMigrator(
    /** Schema version written and read by this build. */
    val currentVersion: Int = AppConfig.CURRENT_VERSION,
    private val migrations: Map<Int, ConfigMigration> = ConfigMigrations.all,
) {
    /** Version stored under [VERSION_FIELD], or `null` when it is absent or not an integer. */
    fun versionOf(raw: JsonObject): Int? {
        val value = raw[VERSION_FIELD] as? JsonPrimitive ?: return null
        if (value.isString) return null
        return value.intOrNull
    }

    /**
     * Applies every migration from the stored version up to [currentVersion].
     *
     * @throws IllegalArgumentException when the config has no integer version, a version
     *   below [MIN_VERSION], or a version newer than this build supports.
     * @throws IllegalStateException when a required migration step is missing.
     */
    fun migrate(raw: JsonObject): JsonObject {
        val stored = versionOf(raw)
            ?: throw IllegalArgumentException("config has no integer $VERSION_FIELD")
        require(stored >= MIN_VERSION) { "config version $stored is invalid" }
        require(stored <= currentVersion) {
            "config version $stored is newer than supported $currentVersion"
        }
        var version = stored
        var migrated = raw
        while (version < currentVersion) {
            val step = migrations[version]
                ?: error("no migration from config version $version")
            migrated = step.migrate(migrated)
            version++
        }
        return JsonObject(migrated + (VERSION_FIELD to JsonPrimitive(currentVersion)))
    }

    companion object {
        /** Top-level field that stores the config schema version. */
        const val VERSION_FIELD = "version"

        private const val MIN_VERSION = 1
    }
}
