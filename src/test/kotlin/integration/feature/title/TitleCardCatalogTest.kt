package com.github.korurg.integration.feature.title

import com.github.korurg.database.GenreRepository
import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.di.configurationModule
import com.github.korurg.di.coroutineModule
import com.github.korurg.di.databaseModule
import com.github.korurg.di.httpClientModule
import com.github.korurg.feature.collection.CollectionStatusService
import com.github.korurg.feature.collection.di.collectionModule
import com.github.korurg.feature.episodes.EpisodeCatalogService
import com.github.korurg.feature.episodes.di.episodesModule
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.title.TitleScenarioSourcesService
import com.github.korurg.feature.title.TitleService
import com.github.korurg.feature.title.TitleStatusService
import com.github.korurg.feature.title.di.titleModule
import com.github.korurg.feature.title.domain.TitleAudioPort
import com.github.korurg.feature.title.domain.TitleLoadError
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.title.domain.TitlePlaybackPort
import com.github.korurg.feature.title.domain.TitleRankingPort
import com.github.korurg.feature.title.domain.TitleRankingRequest
import com.github.korurg.feature.title.domain.TitleReleaseRanking
import com.github.korurg.feature.title.domain.TitleScenarioPorts
import com.github.korurg.feature.title.domain.TitleWatchOutcome
import com.github.korurg.feature.title.domain.TitleWatchPort
import com.github.korurg.feature.title.screen.TitleScreenScenarioService
import com.github.korurg.feature.tmdb.TmdbCatalogRefreshService
import com.github.korurg.feature.tmdb.TmdbCatalogService
import com.github.korurg.feature.tmdb.TmdbCatalogStorageService
import com.github.korurg.feature.tmdb.di.tmdbModule
import com.github.korurg.feature.tmdb.domain.TmdbCastMember
import com.github.korurg.feature.tmdb.domain.TmdbCompany
import com.github.korurg.feature.tmdb.domain.TmdbCountry
import com.github.korurg.feature.tmdb.domain.TmdbCrewMember
import com.github.korurg.feature.tmdb.domain.TmdbGenre
import com.github.korurg.feature.tmdb.domain.TmdbSpokenLanguage
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.feature.torrserver.TorrServerApiService
import com.github.korurg.feature.torrserver.client.TorrServerClient
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.serialization.AppJson
import com.github.korurg.unit.shared.coroutines.testIoDispatcher
import io.ktor.client.HttpClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.mp.KoinPlatform
import java.nio.file.Files
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The title card loads TMDB details through the catalog cache: the first open fills
 * the normalized tables, later opens read them without network, and a failed refresh
 * leaves the stored card usable without an error.
 */
class TitleCardCatalogTest {

    private val directory = Files.createTempDirectory("kmovie-title-card")
    private val ioDispatcher = testIoDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private var fetches = 0
    private var available = true
    private var now = ZonedDateTime.of(2026, 12, 22, 10, 0, 0, 0, ZoneId.of("Europe/Moscow"))
    private var responder: suspend (MediaType, TmdbId) -> TmdbTitleDetails = { type, id ->
        details(type, id.value)
    }

    private val target = TitleOpenTarget.Tmdb(
        id = TmdbId.of(693134),
        type = MediaType.MOVIE,
        title = "Dune",
        releaseYear = 2024,
    )

    @AfterTest
    fun cleanUp() {
        stopKoin()
        scope.cancel()
        directory.toFile().deleteRecursively()
    }

    private fun startAppKoin() {
        startKoin {
            modules(
                databaseModule(databasePath = { directory.resolve("kmovie.db") }),
                configurationModule(configurationPath = directory.resolve("config.json")),
                coroutineModule(),
                httpClientModule(),
                tmdbModule(),
                episodesModule(),
                titleModule(),
                collectionModule(),
                module {
                    single { ReleaseTorrentRepository(get()) }
                    single { WatchProgressRepository(get()) }
                },
            )
        }
    }

    private fun scenario(): TitleScreenScenarioService {
        val koin = KoinPlatform.getKoin()
        val catalog = TmdbCatalogService(
            storage = TmdbCatalogStorageService(
                koin.get<TmdbTitleRepository>(),
                koin.get<GenreRepository>(),
            ),
            fetchDetails = { type, id, _ ->
                fetches++
                responder(type, id)
            },
            isAvailable = { available },
            refreshService = TmdbCatalogRefreshService(now = { now }),
            scope = scope,
            ioDispatcher = ioDispatcher,
        )
        val sources = TitleScenarioSourcesService(
            titleService = koin.get<TitleService>(),
            episodes = koin.get<EpisodeCatalogService>(),
            catalog = catalog,
            search = SearchService(
                connectionsProvider = { emptyList() },
                prepare = { error("Jackett is not used") },
                fetch = { _, _, _ -> error("Jackett is not used") },
            ),
            torrServer = TorrServerApiService(
                TorrServerClient(koin.get<HttpClient>(), AppJson.network) { "http://127.0.0.1:0" },
            ),
            status = TitleStatusService(koin.get<CollectionStatusService>()),
        )
        return TitleScreenScenarioService(sources = sources, ports = ports, ioDispatcher = ioDispatcher)
    }

    private val ports = TitleScenarioPorts(
        ranking = object : TitleRankingPort {
            override suspend fun rank(request: TitleRankingRequest): TitleReleaseRanking = error("Ranking is not used")
        },
        watch = object : TitleWatchPort {
            override val inProgress: StateFlow<Set<String>> = MutableStateFlow(emptySet())

            override suspend fun watch(
                result: SearchResult,
                titleId: Long?,
                continued: EpisodeRef?,
                pickAudio: suspend (List<AudioOption>) -> AudioOption?,
            ): TitleWatchOutcome = error("Watch is not used")
        },
        audio = object : TitleAudioPort {
            override suspend fun optionsFor(result: SearchResult): List<AudioOption> = emptyList()

            override suspend fun rate(option: AudioOption, rating: Int) = Unit
        },
        playback = object : TitlePlaybackPort {
            override fun play(request: PlaybackRequest) = Unit

            override val active: StateFlow<PlaybackRequest?> = MutableStateFlow(null)
        },
    )

    private fun details(type: MediaType, id: Long) = TmdbTitleDetails(
        id = TmdbId.of(id),
        type = type,
        title = "Дюна: Часть вторая",
        originalTitle = "Dune: Part Two",
        overview = "Пустыня",
        tagline = "Таглайн",
        posterPath = "/poster.jpg",
        backdropPath = "/backdrop.jpg",
        releaseYear = 2024,
        voteAverage = 8.5,
        voteCount = 300,
        genres = listOf(TmdbGenre(878, "Фантастика")),
        countries = listOf("США"),
        minutes = 166,
        seasons = emptyList(),
        numberOfSeasons = null,
        numberOfEpisodes = null,
        imdbId = "tt15239678",
        cast = listOf(TmdbCastMember("Тимоти Шаламе", "Пол", id = 101, profilePath = "/actor.jpg")),
        directors = listOf("Дени Вильнёв"),
        homepage = "https://example.com",
        productionCountries = listOf(TmdbCountry("US", "США")),
        companies = listOf(TmdbCompany(1, "Legendary", null, "US")),
        spokenLanguages = listOf(TmdbSpokenLanguage("en", "English")),
        crew = listOf(TmdbCrewMember(201, "Дени Вильнёв", "Director", "Directing")),
        releaseDate = "2024-02-27",
        originalLanguage = "en",
        status = "Released",
        runtimeMinutes = 166,
        budget = 100,
        revenue = 200,
    )

    @Test
    fun `an empty database fetches TMDB details and stores the normalized graph`() {
        startAppKoin()
        val result = runBlocking { scenario().load(target) }

        assertEquals(1, fetches)
        assertNull(result.detailsError)
        assertEquals("Дюна: Часть вторая", result.card?.title)
        assertEquals("movie:693134", result.catalogKey)
        assertTrue(result.card?.hasMetadata == true)
        assertNotNull(result.storedTitleId)
        val saved = assertNotNull(KoinPlatform.getKoin().get<TmdbTitleRepository>().findTitle(MediaType.MOVIE, 693134))
        assertEquals(1, KoinPlatform.getKoin().get<TmdbTitleRepository>().relations(saved.id).cast.size)
    }

    @Test
    fun `a stored card opens from the database without calling TMDB`() {
        startAppKoin()
        val service = scenario()
        runBlocking { service.load(target) }
        responder = { _, _ -> throw TmdbUnreachableException("offline") }

        val second = runBlocking { service.load(target) }

        assertEquals(1, fetches)
        assertNull(second.detailsError)
        assertEquals("Дюна: Часть вторая", second.card?.title)
    }

    @Test
    fun `a failing TMDB refresh does not hide stored details`() {
        startAppKoin()
        val service = scenario()
        runBlocking { service.load(target) }
        now = now.plusDays(1)
        val attempted = CompletableDeferred<Unit>()
        responder = { _, _ ->
            attempted.complete(Unit)
            throw TmdbUnreachableException("offline")
        }

        val second = runBlocking { service.load(target) }
        runBlocking { withTimeout(5_000) { attempted.await() } }

        assertEquals(2, fetches)
        assertNull(second.detailsError)
        assertEquals("Дюна: Часть вторая", second.card?.title)
    }

    @Test
    fun `an empty database and unreachable TMDB report the details error`() {
        startAppKoin()
        responder = { _, _ -> throw TmdbUnreachableException("offline") }

        val result = runBlocking { scenario().load(target) }

        assertEquals(1, fetches)
        assertEquals(TitleLoadError.TMDB_UNREACHABLE, result.detailsError)
        assertEquals("Dune", result.card?.title)
        assertTrue(result.card?.hasMetadata == false)
    }

    @Test
    fun `an unconfigured TMDB does not show a details error`() {
        startAppKoin()
        available = false

        val result = runBlocking { scenario().load(target) }

        assertEquals(0, fetches)
        assertNull(result.detailsError)
        assertEquals("Dune", result.card?.title)
    }
}
