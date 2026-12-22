package com.github.korurg.unit.feature.update.client

import com.github.korurg.feature.update.client.BuildVersion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BuildVersionTest {

    @Test
    fun `running from classes without a manifest version is dev`() {
        assertNull(BuildVersion.current())
    }

    @Test
    fun `a semver manifest version is a release version`() {
        assertEquals("1.2.3", BuildVersion.releaseVersion("1.2.3"))
    }

    @Test
    fun `a missing or non-release manifest version is dev`() {
        assertNull(BuildVersion.releaseVersion(null))
        assertNull(BuildVersion.releaseVersion(""))
        assertNull(BuildVersion.releaseVersion("1.0-SNAPSHOT"))
        assertNull(BuildVersion.releaseVersion("v1.2.3"))
    }
}
