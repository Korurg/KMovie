package di

import com.github.korurg.di.configurationModule
import com.github.korurg.di.audioModule
import com.github.korurg.di.databaseModule
import com.github.korurg.di.httpClientModule
import com.github.korurg.di.jackettModule
import com.github.korurg.di.playerModule
import com.github.korurg.di.serializationModule
import com.github.korurg.di.tmdbModule
import com.github.korurg.di.torrServerModule
import com.github.korurg.feature.home.ContinueWatchingFeed
import com.github.korurg.tmdb.popular.PopularTmdbService
import com.github.korurg.tmdb.TmdbService
import com.github.korurg.torrserver.TorrentAddService
import com.github.korurg.ui.home.HomePage
import com.github.korurg.ui.search.SearchState
import com.github.korurg.ui.settings.TmdbSettingsMenu
import com.github.korurg.ui.tmdb.TmdbState
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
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
                databaseModule(databasePath = { directory.resolve(com.github.korurg.configuration.ConfigurationService.DATABASE_FILE_NAME) }),
                configurationModule(configurationPath = directory.resolve("config.json")),
                serializationModule(),
                httpClientModule(),
                jackettModule(),
                torrServerModule(),
                audioModule(),
                playerModule(),
                tmdbModule(),
            )
        }
        val koin = org.koin.mp.KoinPlatform.getKoin()

        assertNotNull(koin.get<TmdbService>())
        assertNotNull(koin.get<ContinueWatchingFeed>())
        assertNotNull(koin.get<PopularTmdbService>())
        assertNotNull(koin.get<TmdbState>())
        assertNotNull(koin.get<SearchState>())
        // The add service gained a TMDB dependency: its constructor must still be
        // satisfiable from the graph, or Watch fails at the first click.
        assertNotNull(koin.get<TorrentAddService>())
    }

    @Test
    fun `the proxy layer resolves and is wired into the http client`() {
        startKoin {
            modules(
                databaseModule(databasePath = { directory.resolve(com.github.korurg.configuration.ConfigurationService.DATABASE_FILE_NAME) }),
                configurationModule(configurationPath = directory.resolve("config.json")),
                serializationModule(),
                httpClientModule(),
                jackettModule(),
                torrServerModule(),
                audioModule(),
                playerModule(),
                tmdbModule(),
            )
        }
        val koin = org.koin.mp.KoinPlatform.getKoin()

        // A missing single here is not a compile error; it fails when the proxy page or the
        // router first asks for it, which no test would reach otherwise.
        assertNotNull(koin.get<com.github.korurg.proxy.ProxyRouter>())
        assertNotNull(koin.get<com.github.korurg.proxy.HttpClientFactory>())
        assertNotNull(koin.get<com.github.korurg.proxy.ProxyHealthService>())
        assertNotNull(koin.get<io.ktor.client.HttpClient>())
    }
}
