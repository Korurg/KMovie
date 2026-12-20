package com.github.korurg.unit.feature.jackett.ui

import com.github.korurg.shared.platform.openInBrowser
import kotlin.test.Test
import kotlin.test.assertFalse

/** Only web addresses are handed to the system opener. */
class OpenInBrowserTest {

    @Test
    fun `a blank address is rejected`() {
        assertFalse(openInBrowser("  "))
    }

    @Test
    fun `a non-web scheme is not launched`() {
        assertFalse(openInBrowser("file:///etc/passwd"))
    }
}
