package com.github.korurg.configuration

/**
 * Migrations that upgrade stored `config.json` schemas to the current one.
 *
 * A key is the source version and its value returns the config with schema `key + 1`.
 * Version 1 is the first versioned schema; unversioned legacy configs are not migrated.
 */
object ConfigMigrations {
    /** Steps applied by [ConfigMigrator]; add one entry per bumped schema version. */
    val all: Map<Int, ConfigMigration> = emptyMap()
}
