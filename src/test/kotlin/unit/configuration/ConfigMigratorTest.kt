package com.github.korurg.unit.configuration

import com.github.korurg.configuration.ConfigMigration
import com.github.korurg.configuration.ConfigMigrator
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConfigMigratorTest {

    @Test
    fun `version is read only from an integer field`() {
        val migrator = ConfigMigrator()

        assertEquals(1, migrator.versionOf(JsonObject(mapOf("version" to JsonPrimitive(1)))))
        assertNull(migrator.versionOf(JsonObject(emptyMap())))
        assertNull(migrator.versionOf(JsonObject(mapOf("version" to JsonPrimitive("1")))))
        assertNull(migrator.versionOf(JsonObject(mapOf("version" to JsonPrimitive(1.5)))))
    }

    @Test
    fun `migrations run in version order and update the stored version`() {
        val order = mutableListOf<Int>()
        val migrator = ConfigMigrator(
            currentVersion = 3,
            migrations = mapOf(
                1 to ConfigMigration { source ->
                    order += 1
                    JsonObject(source + ("step1" to JsonPrimitive(true)))
                },
                2 to ConfigMigration { source ->
                    order += 2
                    JsonObject(source + ("step2" to JsonPrimitive(true)))
                },
            ),
        )

        val migrated = migrator.migrate(
            JsonObject(mapOf("version" to JsonPrimitive(1), "keep" to JsonPrimitive("x"))),
        )

        assertEquals(listOf(1, 2), order)
        assertEquals(3, migrator.versionOf(migrated))
        assertEquals("x", migrated.getValue("keep").jsonPrimitive.content)
        assertTrue(migrated.containsKey("step1"))
        assertTrue(migrated.containsKey("step2"))
    }

    @Test
    fun `a config already at the current version needs no migrations`() {
        var calls = 0
        val migrator = ConfigMigrator(
            currentVersion = 1,
            migrations = mapOf(
                1 to ConfigMigration {
                    calls++
                    it
                },
            ),
        )
        val source = JsonObject(mapOf("version" to JsonPrimitive(1), "paths" to JsonObject(emptyMap())))

        assertEquals(source, migrator.migrate(source))
        assertEquals(0, calls)
    }

    @Test
    fun `missing or future version fails predictably`() {
        val migrator = ConfigMigrator(currentVersion = 1)

        assertFailsWith<IllegalArgumentException> {
            migrator.migrate(JsonObject(emptyMap()))
        }
        assertFailsWith<IllegalArgumentException> {
            migrator.migrate(JsonObject(mapOf("version" to JsonPrimitive(2))))
        }
        assertFailsWith<IllegalArgumentException> {
            migrator.migrate(JsonObject(mapOf("version" to JsonPrimitive(0))))
        }
    }

    @Test
    fun `a missing migration step fails instead of skipping versions`() {
        val migrator = ConfigMigrator(
            currentVersion = 3,
            migrations = mapOf(1 to ConfigMigration { it }),
        )

        val error = assertFailsWith<IllegalStateException> {
            migrator.migrate(JsonObject(mapOf("version" to JsonPrimitive(1))))
        }
        assertTrue(error.message.orEmpty().contains("version 2"))
    }
}
