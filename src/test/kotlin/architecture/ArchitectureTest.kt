package com.github.korurg.architecture

import com.github.korurg.di.configurationModule
import com.github.korurg.di.databaseModule
import com.github.korurg.di.httpClientModule
import com.github.korurg.di.loggingModule
import com.github.korurg.di.serializationModule
import com.github.korurg.feature.audio.di.audioModule
import com.github.korurg.feature.home.di.homeModule
import com.github.korurg.feature.jackett.di.jackettModule
import com.github.korurg.feature.library.LibraryService
import com.github.korurg.feature.library.WatchRelease
import com.github.korurg.feature.library.di.libraryModule
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.di.playerModule
import com.github.korurg.feature.recommendation.di.recommendationModule
import com.github.korurg.feature.search.di.searchModule
import com.github.korurg.feature.speedtest.di.speedTestModule
import com.github.korurg.feature.title.TitleService
import com.github.korurg.feature.title.di.titleModule
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.di.tmdbModule
import com.github.korurg.feature.torrserver.di.torrServerModule
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.mp.KoinPlatform
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The architecture rules are checked by reading imports, not by trusting review.
 *
 * A library's layering decays silently otherwise: one `import feature…` inside
 * `database` and the dependency graph now runs bottom-up, which only shows up later as
 * an untestable module. These are the rules from `AGENTS.md`.
 */
class ArchitectureTest {

    private val root = File("src/main/kotlin")

    private fun kotlinFiles(): List<File> = root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    /** Package declared by the file itself. */
    private fun packageOf(file: File): String = file.readLines().firstOrNull { it.startsWith("package ") }
        ?.removePrefix("package ")?.trim()
        .orEmpty()

    private fun importsOf(file: File): List<String> = file.readLines()
        .filter { it.startsWith("import ") }
        .map { it.removePrefix("import ").trim() }

    @Test
    fun `database never imports a feature`() {
        val violations = kotlinFiles()
            .filter { packageOf(it).startsWith("com.github.korurg.database") }
            .flatMap { file -> importsOf(file).map { file to it } }
            .filter { (_, import) -> import.startsWith("com.github.korurg.feature.") }

        assertTrue(violations.isEmpty(), "database → feature: $violations")
    }

    @Test
    fun `an integration feature does not import another feature`() {
        val integrations = listOf("tmdb", "jackett", "torrserver", "proxy", "docker")
        val violations = kotlinFiles()
            .filter { file ->
                val pkg = packageOf(file)
                integrations.any { pkg.startsWith("com.github.korurg.feature.$it") }
            }
            .flatMap { file -> importsOf(file).map { file to it } }
            .filter { (file, import) ->
                val own = packageOf(file).split('.').getOrNull(4)
                val imported = import.split('.').getOrNull(4)
                val allowed = (own == "torrserver" || own == "jackett") && imported == "docker"
                imported != null &&
                    import.startsWith("com.github.korurg.feature.") &&
                    imported in integrations &&
                    imported != own &&
                    !allowed
            }

        assertTrue(violations.isEmpty(), "integration → integration: $violations")
    }

    @Test
    fun `screens do not reach a repository directly`() {
        val violations = kotlinFiles()
            .filter { it.name.endsWith("Page.kt") || it.name.endsWith("Host.kt") }
            .flatMap { file -> importsOf(file).map { file to it } }
            .filter { (_, import) ->
                import.startsWith("com.github.korurg.database.") && import.endsWith("Repository")
            }

        assertTrue(violations.isEmpty(), "screen → repository: $violations")
    }

    @Test
    fun `the whole graph resolves without a single missing bean`() {
        startKoin {
            modules(
                loggingModule(),
                databaseModule(),
                configurationModule(),
                serializationModule(),
                httpClientModule(),
                jackettModule(),
                torrServerModule(),
                audioModule(),
                playerModule(),
                tmdbModule(),
                titleModule(),
                searchModule(),
                recommendationModule(),
                speedTestModule(),
                homeModule(),
                libraryModule(),
            )
        }
        // `createdAtStart` alone does not pull lazy singles, so the services the
        // screens ask for are resolved one by one.
        val koin = KoinPlatform.getKoin()
        val services = listOf(
            TmdbService::class,
            TitleService::class,
            LibraryService::class,
            WatchRelease::class,
            PlaybackService::class,
        )
        services.forEach { koin.get(it) }
        stopKoin()
    }
}
