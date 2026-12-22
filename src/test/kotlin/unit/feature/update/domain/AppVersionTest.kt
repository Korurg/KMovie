package com.github.korurg.unit.feature.update.domain

import com.github.korurg.feature.update.domain.AppVersion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppVersionTest {

    @Test
    fun `parses and formats a semver version`() {
        val version = checkNotNull(AppVersion.parse("1.2.3"))

        assertEquals(1, version.major)
        assertEquals(2, version.minor)
        assertEquals(3, version.patch)
        assertEquals("1.2.3", version.toString())
    }

    @Test
    fun `rejects strings that are not strict X Y Z versions`() {
        val invalid = listOf(
            "",
            "1.2",
            "1.2.3.4",
            "v1.2.3",
            "1.2.x",
            "-1.2.3",
            " 1.2.3",
            "1.2.3 ",
            "1.2.3\n",
            "999999999999.0.0",
        )

        invalid.forEach { text -> assertNull(AppVersion.parse(text), "accepted '$text'") }
    }

    @Test
    fun `compares versions numerically instead of lexicographically`() {
        val older = checkNotNull(AppVersion.parse("0.9.0"))
        val newer = checkNotNull(AppVersion.parse("0.10.0"))

        assertTrue(newer > older)
        assertEquals(older, checkNotNull(AppVersion.parse("0.9.0")))
        assertEquals(
            listOf("0.9.0", "0.10.0", "1.0.0", "1.2.3"),
            listOf("1.2.3", "0.10.0", "0.9.0", "1.0.0")
                .map { checkNotNull(AppVersion.parse(it)) }
                .sorted()
                .map { it.toString() },
        )
    }
}
