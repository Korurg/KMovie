package com.github.korurg.integration.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppProfile
import com.github.korurg.database.TasteRepository
import com.github.korurg.di.collectionWiringModule
import com.github.korurg.di.configurationModule
import com.github.korurg.di.coroutineModule
import com.github.korurg.di.databaseModule
import com.github.korurg.di.dockerModule
import com.github.korurg.di.httpClientModule
import com.github.korurg.di.libraryWiringModule
import com.github.korurg.di.loggingModule
import com.github.korurg.di.playbackWiringModule
import com.github.korurg.di.posterStoreModule
import com.github.korurg.di.shellModule
import com.github.korurg.di.torrentsWiringModule
import com.github.korurg.feature.audio.di.audioModule
import com.github.korurg.feature.collection.CollectionService
import com.github.korurg.feature.collection.di.collectionModule
import com.github.korurg.feature.collection.ui.CollectionStateHolder
import com.github.korurg.feature.episodes.di.episodesModule
import com.github.korurg.feature.home.ContinueWatchingService
import com.github.korurg.feature.home.di.homeModule
import com.github.korurg.feature.home.ui.HomeStateHolder
import com.github.korurg.feature.jackett.di.jackettModule
import com.github.korurg.feature.jackett.ui.JackettSettingsStateHolder
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.library.LibraryService
import com.github.korurg.feature.library.WatchReleaseService
import com.github.korurg.feature.library.di.libraryModule
import com.github.korurg.feature.playback.di.playerModule
import com.github.korurg.feature.playback.ui.VlcSettingsStateHolder
import com.github.korurg.feature.proxy.ProxyHealthService
import com.github.korurg.feature.proxy.client.HttpClientFactory
import com.github.korurg.feature.proxy.client.ProxyRouter
import com.github.korurg.feature.proxy.ui.ProxySettingsStateHolder
import com.github.korurg.feature.recommendation.ReleaseRecommenderService
import com.github.korurg.feature.recommendation.di.recommendationModule
import com.github.korurg.feature.recommendation.ui.RecommendationSettingsStateHolder
import com.github.korurg.feature.search.di.searchModule
import com.github.korurg.feature.search.ui.SearchStateHolder
import com.github.korurg.feature.settings.di.settingsModule
import com.github.korurg.feature.settings.ui.GeneralSettingsStateHolder
import com.github.korurg.feature.speedtest.SpeedTestService
import com.github.korurg.feature.speedtest.di.speedTestModule
import com.github.korurg.feature.taste.TasteSurveyService
import com.github.korurg.feature.taste.di.tasteModule
import com.github.korurg.feature.taste.ui.TasteSurveyStateHolder
import com.github.korurg.feature.title.di.titleModule
import com.github.korurg.feature.title.ui.TitleStateHolder
import com.github.korurg.feature.tmdb.TmdbCatalogService
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.di.tmdbModule
import com.github.korurg.feature.tmdb.popular.PopularTmdbService
import com.github.korurg.feature.tmdb.ui.TmdbSettingsStateHolder
import com.github.korurg.feature.torrents.di.torrentsModule
import com.github.korurg.feature.torrents.ui.TorrentsStateHolder
import com.github.korurg.feature.torrserver.di.torrServerModule
import com.github.korurg.feature.torrserver.ui.TorrServerSettingsStateHolder
import com.github.korurg.feature.update.UpdateService
import com.github.korurg.feature.update.di.updateModule
import com.github.korurg.feature.update.ui.UpdatesSettingsStateHolder
import com.github.korurg.shared.language.Language
import com.github.korurg.ui.shell.ShellStateHolder
import com.github.korurg.ui.widgets.PosterImageStore
import io.ktor.client.HttpClient
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.Module
import org.koin.mp.KoinPlatform
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The Koin graph must resolve as a whole.
 *
 * A missing `single` is not a compile error — it fails when a screen first asks for
 * it, which is exactly the runtime the tests cannot reach. This builds the same set
 * of modules as `Main` against a temporary config and database and pulls the
 * services the screens depend on.
 */
class DiGraphTest {

    private val directory = Files.createTempDirectory("kmovie-di")

    @AfterTest
    fun cleanUp() {
        stopKoin()
        directory.toFile().deleteRecursively()
    }

    private fun applicationModules(
        configPath: Path = directory.resolve("config.json"),
        profile: AppProfile = AppProfile.MAIN,
    ): List<Module> = listOf(
        loggingModule(),
        databaseModule(
            databasePath = {
                directory.resolve(ConfigurationService.DATABASE_FILE_NAME)
            },
        ),
        configurationModule(profile = profile, configurationPath = configPath),
        coroutineModule(),
        httpClientModule(),
        posterStoreModule(),
        dockerModule(),
        jackettModule(),
        torrServerModule(),
        audioModule(),
        playerModule(),
        playbackWiringModule(),
        tmdbModule(),
        titleModule(),
        episodesModule(),
        collectionModule(),
        collectionWiringModule(),
        searchModule(),
        recommendationModule(),
        speedTestModule(),
        tasteModule(),
        homeModule(),
        libraryModule(),
        libraryWiringModule(),
        torrentsModule(),
        torrentsWiringModule(),
        settingsModule(),
        updateModule(),
        shellModule(),
    )

    @Test
    fun `tmdb services resolve from the application modules`() {
        startKoin {
            modules(applicationModules())
        }
        val koin = KoinPlatform.getKoin()

        assertNotNull(koin.get<TmdbService>())
        assertNotNull(koin.get<TmdbCatalogService>())
        assertNotNull(koin.get<ContinueWatchingService>())
        assertNotNull(koin.get<PopularTmdbService>())
        assertNotNull(koin.get<HomeStateHolder>())
        assertNotNull(koin.get<SearchStateHolder>())
        assertNotNull(koin.get<ShellStateHolder>())
        assertNotNull(koin.get<TitleStateHolder>())
        assertNotNull(koin.get<TorrentsStateHolder>())
        assertNotNull(koin.get<GeneralSettingsStateHolder>())
        assertNotNull(koin.get<RecommendationSettingsStateHolder>())
        assertNotNull(koin.get<JackettSettingsStateHolder>())
        assertNotNull(koin.get<TmdbSettingsStateHolder>())
        assertNotNull(koin.get<TorrServerSettingsStateHolder>())
        assertNotNull(koin.get<ProxySettingsStateHolder>())
        assertNotNull(koin.get<VlcSettingsStateHolder>())
        assertNotNull(koin.get<UpdateService>())
        assertNotNull(koin.get<UpdatesSettingsStateHolder>())
        assertNotNull(koin.get<PosterImageStore>())
        // Watch is now one pipeline in the library feature: both services must be
        // resolvable, or the search screen and the card fail at the first click.
        assertNotNull(koin.get<LibraryAddService>())
        assertNotNull(koin.get<LibraryService>())
        assertNotNull(koin.get<WatchReleaseService>())
        assertNotNull(koin.get<CollectionService>())
        assertNotNull(koin.get<CollectionStateHolder>())
        assertNotNull(koin.get<TasteRepository>())
        assertNotNull(koin.get<TasteSurveyService>())
        assertNotNull(koin.get<TasteSurveyStateHolder>())
    }

    @Test
    fun `the language starts from the persisted config`() {
        val configPath = directory.resolve("config.json")
        Files.writeString(configPath, """{"version":1,"generalConfig":{"language":"ru"}}""")
        startKoin {
            modules(applicationModules(configPath))
        }
        val koin = KoinPlatform.getKoin()

        assertEquals(
            Language.RU,
            koin.get<ConfigurationService>().appConfig.generalConfig.language,
        )
    }

    @Test
    fun `the dev profile writes its config with the dev data root`() {
        val configPath = directory.resolve("dev").resolve("config.json")
        startKoin {
            modules(applicationModules(configPath = configPath, profile = AppProfile.DEV))
        }
        val configuration = KoinPlatform.getKoin().get<ConfigurationService>()

        assertTrue(Files.exists(configPath))
        assertEquals(AppProfile.DEV.dataRoot, configuration.appConfig.paths.root)
    }

    @Test
    fun `the proxy layer resolves and is wired into the http client`() {
        startKoin {
            modules(applicationModules())
        }
        val koin = KoinPlatform.getKoin()

        // A missing single here is not a compile error; it fails when the proxy page or the
        // router first asks for it, which no test would reach otherwise.
        assertNotNull(koin.get<ProxyRouter>())
        assertNotNull(koin.get<HttpClientFactory>())
        assertNotNull(koin.get<ProxyHealthService>())
        assertNotNull(koin.get<SpeedTestService>())
        assertNotNull(koin.get<ReleaseRecommenderService>())
        assertNotNull(koin.get<HttpClient>())
    }
}
