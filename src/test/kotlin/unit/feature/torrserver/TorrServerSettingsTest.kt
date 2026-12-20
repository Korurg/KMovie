package com.github.korurg.unit.feature.torrserver

import com.github.korurg.feature.torrserver.api.response.TorrServerSettings
import com.github.korurg.feature.torrserver.domain.TorrServerSettingsData
import com.github.korurg.feature.torrserver.domain.desiredServerSettings
import com.github.korurg.feature.torrserver.domain.torrServerRequiresContainerRecreate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TorrServerSettingsTest {

    @Test
    fun `desired settings enable disk cache and keep seeding`() {
        val cfg = TorrServerSettingsData(
            cachePerTorrentBytes = 1024L,
            torrentLifetimeSeconds = 15,
            seedingEnabled = true,
        )

        val desired = desiredServerSettings(cfg)

        assertEquals(1024L, desired.cacheSize)
        assertEquals(true, desired.useDisk)
        assertEquals("/opt/ts/torrents", desired.torrentsSavePath)
        assertEquals(false, desired.removeCacheOnDrop)
        assertEquals(15, desired.torrentDisconnectTimeout)
        assertEquals(false, desired.disableUpload)
    }

    @Test
    fun `seeding switch maps to DisableUpload`() {
        assertEquals(
            true,
            desiredServerSettings(TorrServerSettingsData(seedingEnabled = false)).disableUpload,
        )
    }

    @Test
    fun `lifetime is clamped to the server limit`() {
        assertEquals(
            60,
            desiredServerSettings(TorrServerSettingsData(torrentLifetimeSeconds = 600)).torrentDisconnectTimeout,
        )
        assertEquals(
            TorrServerSettingsData.MIN_TORRENT_LIFETIME_SECONDS,
            desiredServerSettings(TorrServerSettingsData(torrentLifetimeSeconds = 0)).torrentDisconnectTimeout,
        )
    }

    @Test
    fun `differ compares only fields kmovie manages`() {
        val current = TorrServerSettings(
            cacheSize = 10,
            disableUpload = false,
            torrentDisconnectTimeout = 30,
            preloadCache = 50,
        )
        val desired = TorrServerSettings(cacheSize = 10, disableUpload = false, torrentDisconnectTimeout = 30)

        assertFalse(current.differsFrom(desired))
        assertTrue(current.differsFrom(desired.copy(cacheSize = 20)))
        assertTrue(current.differsFrom(desired.copy(disableUpload = true)))
        assertFalse(current.differsFrom(desired.copy(preloadCache = 50)))
    }

    @Test
    fun `image port and folders recreate the container`() {
        val base = TorrServerSettingsData()

        assertTrue(
            torrServerRequiresContainerRecreate(
                base,
                base.copy(image = "ghcr.io/yourok/torrserver:MatriX.152"),
            ),
        )
        assertTrue(torrServerRequiresContainerRecreate(base, base.copy(port = 8091)))
        assertTrue(torrServerRequiresContainerRecreate(base, base.copy(cachePath = "/tmp/cache")))
        assertTrue(torrServerRequiresContainerRecreate(base, base.copy(configPath = "/tmp/config")))
        assertTrue(torrServerRequiresContainerRecreate(base, base.copy(manageContainer = false)))
    }

    @Test
    fun `cache lifetime seeding and cleanup window are live settings`() {
        val base = TorrServerSettingsData()

        assertFalse(torrServerRequiresContainerRecreate(base, base.copy(cachePerTorrentBytes = 5L shl 30)))
        assertFalse(torrServerRequiresContainerRecreate(base, base.copy(torrentLifetimeSeconds = 45)))
        assertFalse(torrServerRequiresContainerRecreate(base, base.copy(deleteOlderThanDays = 30)))
        assertFalse(torrServerRequiresContainerRecreate(base, base.copy(seedingEnabled = false)))
    }

    @Test
    fun `delete older than days are converted to seconds and zero disables cleanup`() {
        assertEquals(7L * 24 * 3600, TorrServerSettingsData(deleteOlderThanDays = 7).deleteOlderThanSeconds)
        assertEquals(0L, TorrServerSettingsData(deleteOlderThanDays = 0).deleteOlderThanSeconds)
        assertEquals(0L, TorrServerSettingsData(deleteOlderThanDays = -5).deleteOlderThanSeconds)
    }
}
