package com.github.korurg.di

import com.github.korurg.feature.audio.di.audioModule
import com.github.korurg.feature.home.ContinueWatchingFeed
import com.github.korurg.feature.home.di.homeModule
import com.github.korurg.feature.jackett.di.jackettModule
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.library.LibraryService
import com.github.korurg.feature.library.WatchRelease
import com.github.korurg.feature.library.di.libraryModule
import com.github.korurg.feature.playback.di.playerModule
import com.github.korurg.feature.proxy.HttpClientFactory
import com.github.korurg.feature.proxy.ProxyHealthService
import com.github.korurg.feature.proxy.ProxyRouter
import com.github.korurg.feature.recommendation.ReleaseRecommender
import com.github.korurg.feature.recommendation.di.recommendationModule
import com.github.korurg.feature.search.di.searchModule
import com.github.korurg.feature.search.ui.SearchState
import com.github.korurg.feature.speedtest.SpeedTestService
import com.github.korurg.feature.speedtest.di.speedTestModule
import com.github.korurg.feature.title.di.titleModule
import com.github.korurg.feature.title.ui.TmdbState
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.di.tmdbModule
import com.github.korurg.feature.tmdb.popular.PopularTmdbService
import com.github.korurg.feature.torrserver.di.torrServerModule
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.language.LanguageState
import io.ktor.client.HttpClient
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.mp.KoinPlatform
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * The Koin graph must resolve as a whole.
 *
 * A missing `single` is not a compile error — it fails when a screen first asks for
 * it, which is exactly the runtime the tests cannot reach. This builds the same set
 * of modules as `Main` against a temporary config and database and pulls the
 * services the TMDB screens depend on.
 */
class DiGraphTest {

    private val directory = Files.createTempDirectory("kmovie-di")

    @AfterTest
    fun cleanUp() {
        stopKoin()
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `tmdb services resolve from the application modules`() {
        startKoin {
            modules(
                loggingModule(),
                databaseModule(
                    databasePath = {
                        directory.resolve(com.github.korurg.configuration.ConfigurationService.DATABASE_FILE_NAME)
                    },
                ),
                configurationModule(configurationPath = directory.resolve("config.json")),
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
        val koin = KoinPlatform.getKoin()

        assertNotNull(koin.get<TmdbService>())
        assertNotNull(koin.get<ContinueWatchingFeed>())
        assertNotNull(koin.get<PopularTmdbService>())
        assertNotNull(koin.get<TmdbState>())
        assertNotNull(koin.get<SearchState>())
        // Watch is now one pipeline in the library feature: both services must be
        // resolvable, or the search screen and the card fail at the first click.
        assertNotNull(koin.get<LibraryAddService>())
        assertNotNull(koin.get<LibraryService>())
        assertNotNull(koin.get<WatchRelease>())
    }

    @Test
    fun `the language state starts from the persisted config`() {
        val configPath = directory.resolve("config.json")
        Files.writeString(configPath, """{"generalConfig":{"language":"ru"}}""")
        startKoin {
            modules(
                loggingModule(),
                databaseModule(
                    databasePath = {
                        directory.resolve(com.github.korurg.configuration.ConfigurationService.DATABASE_FILE_NAME)
                    },
                ),
                configurationModule(configurationPath = configPath),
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
        val koin = KoinPlatform.getKoin()

        assertEquals(
            Language.RU,
            koin.get<LanguageState>().language,
        )
    }

    @Test
    fun `the proxy layer resolves and is wired into the http client`() {
        startKoin {
            modules(
                loggingModule(),
                databaseModule(
                    databasePath = {
                        directory.resolve(com.github.korurg.configuration.ConfigurationService.DATABASE_FILE_NAME)
                    },
                ),
                configurationModule(configurationPath = directory.resolve("config.json")),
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
        val koin = KoinPlatform.getKoin()

        // A missing single here is not a compile error; it fails when the proxy page or the
        // router first asks for it, which no test would reach otherwise.
        assertNotNull(koin.get<ProxyRouter>())
        assertNotNull(koin.get<HttpClientFactory>())
        assertNotNull(koin.get<ProxyHealthService>())
        assertNotNull(koin.get<SpeedTestService>())
        assertNotNull(koin.get<ReleaseRecommender>())
        assertNotNull(koin.get<HttpClient>())
    }
}
