package com.github.korurg.unit.feature.update.domain

import com.github.korurg.feature.update.domain.DownloadProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DownloadProgressTest {

    @Test
    fun `fraction is downloaded bytes over a known total`() {
        assertEquals(0.5f, DownloadProgress(downloadedBytes = 50, totalBytes = 100).fraction)
        assertEquals(1f, DownloadProgress(downloadedBytes = 150, totalBytes = 100).fraction)
    }

    @Test
    fun `fraction is unknown without a positive total`() {
        assertNull(DownloadProgress(downloadedBytes = 50, totalBytes = null).fraction)
        assertNull(DownloadProgress(downloadedBytes = 50, totalBytes = 0).fraction)
    }
}
