package com.github.korurg.unit.ui

import com.github.korurg.shared.status.TitleStatus
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Guards the resource bundles the UI reads strings from.
 *
 * A key is a plain string in the code, so a typo compiles and the screen shows
 * `{key}` instead of text. The bundles are compared with each other, and every key the
 * sources pass to `localizedText` or store as an error/notice key must be present.
 */
class MessagesBundleTest {

    private fun bundle(path: String): Properties = Properties().apply {
        Thread.currentThread().contextClassLoader
            .getResourceAsStream(path)?.use { load(it) }
            ?: error("bundle $path is missing")
    }

    private val english = bundle("i18n/messages.properties")
    private val russian = bundle("i18n/messages_ru.properties")

    @Test
    fun `english and russian bundles carry the same keys`() {
        assertEquals(english.stringPropertyNames(), russian.stringPropertyNames())
    }

    @Test
    fun `every message key used in the code is in the bundle`() {
        val keys = english.stringPropertyNames()
        val missing = usedKeys()
            .filter { it !in keys }
            .sorted()
        assertTrue(missing.isEmpty(), "keys missing from messages.properties: $missing")
    }

    @Test
    fun `every collection status label is in both bundles`() {
        val englishKeys = english.stringPropertyNames()
        val russianKeys = russian.stringPropertyNames()
        TitleStatus.entries.forEach { status ->
            assertTrue(status.labelKey in englishKeys, "missing ${status.labelKey} in messages.properties")
            assertTrue(status.labelKey in russianKeys, "missing ${status.labelKey} in messages_ru.properties")
        }
    }

    /** Keys passed to `localizedText` and keys stored for the UI to localize later. */
    private fun usedKeys(): Set<String> {
        val root = File("src/main/kotlin")
        val localizedCall = Regex("""localizedText\(\s*"([^"$]+)"""")
        val messageProperty = Regex(
            """(?:error|notice|messageKey|Error)\s*=\s*"([a-z][A-Za-z0-9]*)"""",
        )
        return root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                val text = file.readText()
                localizedCall.findAll(text).map { it.groupValues[1] } +
                    messageProperty.findAll(text).map { it.groupValues[1] }
            }
            .toSet()
    }
}
