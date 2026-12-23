package com.github.korurg.unit.configuration

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppPaths
import com.github.korurg.configuration.model.AppProfile
import com.github.korurg.configuration.model.TmdbConfig
import com.github.korurg.configuration.model.TorrServerConfig
import com.github.korurg.logging.LoggingService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * The launch profile selects an isolated config folder and data root: source builds and
 * nightlies run in `dev`, versioned releases keep the historical `main` location.
 */
class AppProfileTest {

    @Test
    fun `no profile argument picks main for a release build and dev otherwise`() {
        assertEquals(AppProfile.MAIN, AppProfile.select(emptyList(), releaseBuild = true))
        assertEquals(AppProfile.DEV, AppProfile.select(emptyList(), releaseBuild = false))
    }

    @Test
    fun `an explicit profile overrides the build default`() {
        assertEquals(AppProfile.DEV, AppProfile.select(listOf("--profile=dev"), releaseBuild = true))
        assertEquals(AppProfile.MAIN, AppProfile.select(listOf("--profile=main"), releaseBuild = false))
    }

    @Test
    fun `a separate profile argument is accepted`() {
        assertEquals(AppProfile.DEV, AppProfile.select(listOf("--profile", "dev"), releaseBuild = true))
        assertEquals(AppProfile.MAIN, AppProfile.select(listOf("--profile", "main"), releaseBuild = false))
    }

    @Test
    fun `unrelated arguments are ignored`() {
        assertEquals(AppProfile.MAIN, AppProfile.select(listOf("--other", "value"), releaseBuild = true))
        assertEquals(AppProfile.DEV, AppProfile.select(listOf("--profile=dev", "--other"), releaseBuild = true))
    }

    @Test
    fun `an unknown profile fails with the available names`() {
        val error = assertFailsWith<IllegalArgumentException> {
            AppProfile.select(listOf("--profile=prod"), releaseBuild = true)
        }

        assertTrue(error.message.orEmpty().contains("prod"))
        assertTrue(error.message.orEmpty().contains("main"))
        assertTrue(error.message.orEmpty().contains("dev"))
    }

    @Test
    fun `a profile option without a value fails`() {
        assertFailsWith<IllegalArgumentException> {
            AppProfile.select(listOf("--profile"), releaseBuild = true)
        }
    }

    @Test
    fun `conflicting profiles fail`() {
        assertFailsWith<IllegalArgumentException> {
            AppProfile.select(listOf("--profile=dev", "--profile=main"), releaseBuild = true)
        }
    }

    @Test
    fun `each profile keeps config logs database and caches in its own folder`() {
        val mainRoot = AppPaths(AppProfile.MAIN.dataRoot).rootPath()
        val devRoot = AppPaths(AppProfile.DEV.dataRoot).rootPath()
        val mainConfig = ConfigurationService.defaultConfigPath(AppProfile.MAIN).toAbsolutePath().normalize()
        val devConfig = ConfigurationService.defaultConfigPath(AppProfile.DEV).toAbsolutePath().normalize()

        assertNotEquals(mainRoot, devRoot)
        assertEquals(AppPaths.DEFAULT_ROOT, AppProfile.MAIN.dataRoot)
        assertEquals("~/.kmovie-dev", AppProfile.DEV.dataRoot)
        assertEquals(mainRoot, mainConfig.parent)
        assertEquals(devRoot, devConfig.parent)
        assertNotEquals(mainConfig, devConfig)
        assertNotEquals(LoggingService.logsDirFor(mainConfig), LoggingService.logsDirFor(devConfig))
        assertEquals(mainRoot.resolve("logs"), LoggingService.logsDirFor(mainConfig).toAbsolutePath().normalize())
        assertEquals(devRoot.resolve("logs"), LoggingService.logsDirFor(devConfig).toAbsolutePath().normalize())
        assertEquals(
            mainRoot.resolve(ConfigurationService.DATABASE_FILE_NAME).toString(),
            AppPaths(AppProfile.MAIN.dataRoot).resolve(ConfigurationService.DATABASE_FILE_NAME),
        )
        assertEquals(
            devRoot.resolve(ConfigurationService.DATABASE_FILE_NAME).toString(),
            AppPaths(AppProfile.DEV.dataRoot).resolve(ConfigurationService.DATABASE_FILE_NAME),
        )
        assertEquals(
            devRoot.resolve(TmdbConfig.DEFAULT_POSTER_CACHE_PATH).toString(),
            AppPaths(AppProfile.DEV.dataRoot).resolve(TmdbConfig.DEFAULT_POSTER_CACHE_PATH),
        )
        assertEquals(
            devRoot.resolve(TorrServerConfig.DEFAULT_CACHE_PATH).toString(),
            AppPaths(AppProfile.DEV.dataRoot).resolve(TorrServerConfig.DEFAULT_CACHE_PATH),
        )
    }

    @Test
    fun `a fresh dev config starts with the dev data root`() {
        val main = AppProfile.MAIN.defaultConfig()
        val dev = AppProfile.DEV.defaultConfig()

        assertEquals(AppPaths(AppProfile.MAIN.dataRoot), main.paths)
        assertEquals(AppPaths(AppProfile.DEV.dataRoot), dev.paths)
        assertNotEquals(main.paths, dev.paths)
    }
}
