package com.github.korurg.unit.ui

import com.github.korurg.ui.i18n.fill
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Placeholder substitution is one function now, and the failure it prevents is silent
 * (`{n}` on screen), so the edges are pinned: several placeholders, a missing one, and
 * a value of a non-string type.
 */
class LocalizedTextFillTest {

    @Test
    fun `every placeholder is replaced`() {
        val filled = fill("{seasons} seasons · {episodes} episodes", arrayOf("seasons" to 3, "episodes" to 30))

        assertEquals("3 seasons · 30 episodes", filled)
    }

    @Test
    fun `the same placeholder twice is replaced everywhere`() {
        assertEquals("2 of 2", fill("{n} of {n}", arrayOf("n" to 2)))
    }

    @Test
    fun `a missing argument leaves the template as it was written`() {
        // The logger warns; the visible text keeps the braces, which is what a
        // forgotten argument looks like and why the warning exists.
        assertEquals("Hello {name}", fill("Hello {name}", emptyArray()))
    }

    @Test
    fun `a null value becomes an empty string, not the word null`() {
        assertEquals("Hello ", fill("Hello {name}", arrayOf("name" to null)))
    }

    @Test
    fun `a value with braces is not substituted again`() {
        assertEquals("Hello {name}", fill("Hello {x}", arrayOf("x" to "{name}")))
    }
}
