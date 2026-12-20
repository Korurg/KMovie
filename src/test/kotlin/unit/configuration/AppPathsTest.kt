package com.github.korurg.unit.configuration

import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.configuration.model.AppPaths
import com.github.korurg.configuration.model.TmdbConfig
import com.github.korurg.configuration.model.TorrServerConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every configurable path is stored relative to one data root, so moving the install
 * is a single setting and a fresh config file reads as `tmdb/posters` instead of an
 * absolute path that is wrong on another machine.
 */
class AppPathsTest {

    private val root = "/data/kmovie"

    @Test
    fun `defaults are relative to the data root`() {
        assertEquals("tmdb/posters", TmdbConfig.DEFAULT_POSTER_CACHE_PATH)
        assertEquals("torrserver/cache", TorrServerConfig.DEFAULT_CACHE_PATH)
        assertEquals("torrserver/config", TorrServerConfig.DEFAULT_CONFIG_PATH)
    }

    @Test
    fun `a relative path resolves under the configured root`() {
        val paths = AppPaths(root)

        assertEquals("$root/tmdb/posters", paths.resolve(TmdbConfig.DEFAULT_POSTER_CACHE_PATH))
        assertEquals("$root/torrserver/cache", paths.resolve(TorrServerConfig.DEFAULT_CACHE_PATH))
        assertEquals(AppConfig().paths.root, AppPaths.DEFAULT_ROOT)
    }

    @Test
    fun `an absolute path is used as it is`() {
        val paths = AppPaths(root)

        assertEquals("/mnt/media/posters", paths.resolve("/mnt/media/posters"))
        assertEquals("/mnt/cache", paths.resolve(" /mnt/cache "))
    }

    @Test
    fun `home is expanded so docker gets an absolute path`() {
        val home = System.getProperty("user.home")
        val paths = AppPaths("~/.kmovie")

        assertEquals(home, paths.resolve("~"))
        assertEquals("$home/.kmovie/tmdb/posters", paths.resolve(TmdbConfig.DEFAULT_POSTER_CACHE_PATH))
        assertTrue(paths.rootPath().isAbsolute)
    }

    @Test
    fun `a moved root moves every default with it`() {
        val first = AppPaths("/first")
        val second = AppPaths("/second")

        assertEquals("/first/tmdb/posters", first.resolve(TmdbConfig.DEFAULT_POSTER_CACHE_PATH))
        assertEquals("/second/tmdb/posters", second.resolve(TmdbConfig.DEFAULT_POSTER_CACHE_PATH))
    }
}
