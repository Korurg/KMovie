package com.github.korurg.configuration

import kotlinx.serialization.json.JsonObject

/**
 * A pure transformation of the stored config JSON from one schema version to the
 * next. It must not read or write files and must not decode into the application model.
 */
fun interface ConfigMigration {
    fun migrate(source: JsonObject): JsonObject
}
