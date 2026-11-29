package torrserver

import com.github.korurg.configuration.data.TorrServerConfig
import com.github.korurg.torrserver.desiredServerSettings
import com.github.korurg.torrserver.api.response.TorrServerSettings
import com.github.korurg.torrserver.resolveHostPath
import com.github.korurg.torrserver.torrServerRequiresContainerRecreate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TorrServerSettingsTest {

    @Test
    fun `desired settings enable disk cache and keep seeding`() {
        val cfg = TorrServerConfig(
            cachePerTorrentBytes = 1024L,
            torrentLifetimeSeconds = 15,
            seedingEnabled = true,
        )

        val desired = desiredServerSettings(cfg)

        assertEquals(1024L, desired.CacheSize)
        assertEquals(true, desired.UseDisk)
        assertEquals("/opt/ts/torrents", desired.TorrentsSavePath)
        assertEquals(false, desired.RemoveCacheOnDrop)
        assertEquals(15, desired.TorrentDisconnectTimeout)
        assertEquals(false, desired.DisableUpload)
    }

    @Test
    fun `seeding switch maps to DisableUpload`() {
        assertEquals(true, desiredServerSettings(TorrServerConfig(seedingEnabled = false)).DisableUpload)
    }

    @Test
    fun `lifetime is clamped to the server limit`() {
        assertEquals(
            60,
            desiredServerSettings(TorrServerConfig(torrentLifetimeSeconds = 600)).TorrentDisconnectTimeout,
        )
        assertEquals(
            TorrServerConfig.MIN_TORRENT_LIFETIME_SECONDS,
            desiredServerSettings(TorrServerConfig(torrentLifetimeSeconds = 0)).TorrentDisconnectTimeout,
        )
    }

    @Test
    fun `differ compares only fields kmovie manages`() {
        val current = TorrServerSettings(
            CacheSize = 10,
            DisableUpload = false,
            TorrentDisconnectTimeout = 30,
            PreloadCache = 50,
        )
        val desired = TorrServerSettings(CacheSize = 10, DisableUpload = false, TorrentDisconnectTimeout = 30)

        assertFalse(current.differsFrom(desired))
        assertTrue(current.differsFrom(desired.copy(CacheSize = 20)))
        assertTrue(current.differsFrom(desired.copy(DisableUpload = true)))
        assertFalse(current.differsFrom(desired.copy(PreloadCache = 50)))
    }

    @Test
    fun `paths expand home and stay absolute`() {
        val home = System.getProperty("user.home")

        assertEquals("$home/.kmovie/torrserver/cache", resolveHostPath("~/.kmovie/torrserver/cache"))
        assertEquals(home, resolveHostPath("~"))
        assertTrue(resolveHostPath("relative/path").startsWith("/"))
    }

    @Test
    fun `image port and folders recreate the container`() {
        val base = TorrServerConfig()

        assertTrue(torrServerRequiresContainerRecreate(base, base.copy(image = "ghcr.io/yourok/torrserver:MatriX.152")))
        assertTrue(torrServerRequiresContainerRecreate(base, base.copy(port = 8091)))
        assertTrue(torrServerRequiresContainerRecreate(base, base.copy(cachePath = "/tmp/cache")))
        assertTrue(torrServerRequiresContainerRecreate(base, base.copy(configPath = "/tmp/config")))
        assertTrue(torrServerRequiresContainerRecreate(base, base.copy(manageContainer = false)))
    }

    @Test
    fun `cache lifetime seeding and cleanup window are live settings`() {
        val base = TorrServerConfig()

        assertFalse(torrServerRequiresContainerRecreate(base, base.copy(cachePerTorrentBytes = 5L shl 30)))
        assertFalse(torrServerRequiresContainerRecreate(base, base.copy(torrentLifetimeSeconds = 45)))
        assertFalse(torrServerRequiresContainerRecreate(base, base.copy(deleteOlderThanDays = 30)))
        assertFalse(torrServerRequiresContainerRecreate(base, base.copy(seedingEnabled = false)))
    }

    @Test
    fun `delete older than days are converted to seconds and zero disables cleanup`() {
        assertEquals(7L * 24 * 3600, TorrServerConfig(deleteOlderThanDays = 7).deleteOlderThanSeconds)
        assertEquals(0L, TorrServerConfig(deleteOlderThanDays = 0).deleteOlderThanSeconds)
        assertEquals(0L, TorrServerConfig(deleteOlderThanDays = -5).deleteOlderThanSeconds)
    }
}
