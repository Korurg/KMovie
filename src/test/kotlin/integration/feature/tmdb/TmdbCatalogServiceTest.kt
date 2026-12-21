package com.github.korurg.integration.feature.tmdb

import com.github.korurg.database.GenreRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.database.domain.tmdb.TmdbTitleSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbTitleTranslation
import com.github.korurg.feature.tmdb.TmdbCatalogRefreshService
import com.github.korurg.feature.tmdb.TmdbCatalogService
import com.github.korurg.feature.tmdb.TmdbCatalogStorageService
import com.github.korurg.feature.tmdb.domain.TmdbCastMember
import com.github.korurg.feature.tmdb.domain.TmdbCompany
import com.github.korurg.feature.tmdb.domain.TmdbCountry
import com.github.korurg.feature.tmdb.domain.TmdbCrewMember
import com.github.korurg.feature.tmdb.domain.TmdbGenre
import com.github.korurg.feature.tmdb.domain.TmdbSeason
import com.github.korurg.feature.tmdb.domain.TmdbSpokenLanguage
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.unit.shared.coroutines.testIoDispatcher
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import liquibase.Contexts
import liquibase.LabelExpression
import liquibase.Liquibase
import liquibase.database.DatabaseFactory
import liquibase.database.jvm.JdbcConnection
import liquibase.resource.ClassLoaderResourceAccessor
import org.babyfish.jimmer.sql.dialect.SQLiteDialect
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.newKSqlClient
import org.babyfish.jimmer.sql.runtime.ConnectionManager
import java.nio.file.Files
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.io.path.absolutePathString
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * The catalog serves TMDB details from the normalized tables: an empty database is
 * filled by one synchronous fetch, stored details come back at once while a single
 * background refresh runs, and a failed refresh leaves the stored details intact.
 */
class TmdbCatalogServiceTest {

    private val directory = Files.createTempDirectory("kmovie-catalog")
    private val databasePath = directory.resolve("kmovie.db")

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
            connectionInitSql = "PRAGMA foreign_keys = ON"
        },
    )

    private val sql: KSqlClient
    private val titleRepository: TmdbTitleRepository
    private val genreRepository: GenreRepository
    private val ioDispatcher = testIoDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private var fetches = 0
    private var available = true
    private val requestedLanguages = mutableListOf<Language>()
    private var now = ZonedDateTime.of(2026, 12, 22, 10, 0, 0, 0, ZoneId.of("Europe/Moscow"))
    private var responder: suspend (MediaType, TmdbId) -> TmdbTitleDetails = { type, id ->
        richDetails(type, id.value)
    }

    init {
        dataSource.connection.use { connection ->
            val database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(JdbcConnection(connection))
            Liquibase("db/changelog/db.changelog-master.yaml", ClassLoaderResourceAccessor(), database)
                .use { it.update(Contexts(), LabelExpression()) }
        }
        sql = newKSqlClient {
            setDialect(SQLiteDialect())
            setConnectionManager(ConnectionManager.simpleConnectionManager(dataSource))
        }
        titleRepository = TmdbTitleRepository(sql)
        genreRepository = GenreRepository(sql)
    }

    @AfterTest
    fun cleanUp() {
        scope.cancel()
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    private fun createService(): TmdbCatalogService = TmdbCatalogService(
        storage = TmdbCatalogStorageService(titleRepository, genreRepository),
        fetchDetails = { type, id, language ->
            fetches++
            requestedLanguages += language
            responder(type, id)
        },
        isAvailable = { available },
        refreshService = TmdbCatalogRefreshService(now = { now }),
        scope = scope,
        ioDispatcher = ioDispatcher,
    )

    private fun richDetails(type: MediaType, id: Long) = TmdbTitleDetails(
        id = TmdbId.of(id),
        type = type,
        title = "Разделение",
        originalTitle = "Severance",
        overview = "Overview",
        tagline = "Tagline",
        posterPath = "/poster.jpg",
        backdropPath = "/backdrop.jpg",
        releaseYear = 2022,
        voteAverage = 8.7,
        voteCount = 2341,
        genres = listOf(TmdbGenre(18, "Драма")),
        countries = listOf("США"),
        minutes = 55,
        seasons = listOf(
            TmdbSeason(
                seasonNumber = 1,
                name = "Сезон 1",
                episodeCount = 9,
                airYear = 2022,
                posterPath = "/season.jpg",
                tmdbSeasonId = 111,
                airDate = "2022-02-18",
                overview = "Season overview",
            ),
        ),
        numberOfSeasons = 2,
        numberOfEpisodes = 19,
        imdbId = "tt11280740",
        cast = listOf(TmdbCastMember("Адам Скотт", "Марк", id = 101, profilePath = "/actor.jpg")),
        directors = listOf("Бен Стиллер"),
        homepage = "https://example.com",
        productionCountries = listOf(TmdbCountry("US", "США")),
        companies = listOf(TmdbCompany(200, "Studio", "/logo.png", "US")),
        spokenLanguages = listOf(TmdbSpokenLanguage("en", "English")),
        crew = listOf(TmdbCrewMember(301, "Бен Стиллер", "Director", "Directing")),
        firstAirDate = "2022-02-18",
        lastAirDate = "2022-04-01",
        originalLanguage = "en",
        status = "Ended",
        episodeRunTimeMinutes = 55,
        tvdbId = 1234,
        budget = 100,
        revenue = 200,
    )

    private fun saveSummary(now: Long) {
        titleRepository.saveTitle(
            TmdbTitleSaveRequest(
                mediaType = MediaType.MOVIE,
                tmdbId = 693134,
                translation = TmdbTitleTranslation(
                    language = Language.RU,
                    title = "Дюна: Часть вторая (кратко)",
                    overview = "Краткое описание",
                ),
                posterPath = "/poster.jpg",
                releaseDate = "2024",
                voteAverage = 8.1,
            ),
            now,
        )
    }

    @Test
    fun `a summary saved today is refreshed in the background while the summary shows at once`() {
        val millis = now.toInstant().toEpochMilli()
        saveSummary(millis)
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        responder = { _, _ ->
            started.complete(Unit)
            release.await()
            richDetails(MediaType.MOVIE, 693134)
        }
        val service = createService()
        val id = TmdbId.of(693134)

        runBlocking {
            val update = async(start = CoroutineStart.UNDISPATCHED) {
                withTimeout(5_000) { service.updates.first() }
            }
            val summary = service.details(MediaType.MOVIE, id, Language.RU)
            assertEquals("Дюна: Часть вторая (кратко)", summary.title)
            started.await()
            release.complete(Unit)
            assertEquals("movie:693134", update.await().key)
        }

        assertEquals(1, fetches)
        val stored = assertNotNull(titleRepository.findTitle(MediaType.MOVIE, 693134))
        assertEquals(millis, stored.detailsFetchedAt)
        assertNotNull(titleRepository.relations(stored.id).cast.firstOrNull())
        val completed = runBlocking { service.details(MediaType.MOVIE, id, Language.RU) }
        assertEquals("Разделение", completed.title)
        assertEquals(55, completed.minutes)
        assertEquals(2022, completed.releaseYear)
        assertEquals("tt11280740", completed.imdbId)

        saveSummary(millis + 1)
        val preserved = assertNotNull(titleRepository.findTitle(MediaType.MOVIE, 693134))
        assertEquals(millis, preserved.detailsFetchedAt)
    }

    @Test
    fun `a stored summary is returned when TMDB is unavailable`() {
        saveSummary(now.toInstant().toEpochMilli())
        available = false
        val service = createService()

        val details = runBlocking { service.details(MediaType.MOVIE, TmdbId.of(693134), Language.RU) }

        assertEquals(0, fetches)
        assertEquals("Дюна: Часть вторая (кратко)", details.title)
        assertEquals("Краткое описание", details.overview)
    }

    @Test
    fun `a failing background refresh keeps the stored summary`() {
        saveSummary(now.toInstant().toEpochMilli())
        val attempted = CompletableDeferred<Unit>()
        responder = { _, _ ->
            attempted.complete(Unit)
            throw TmdbUnreachableException("offline")
        }
        val service = createService()

        val details = runBlocking { service.details(MediaType.MOVIE, TmdbId.of(693134), Language.RU) }
        runBlocking { withTimeout(5_000) { attempted.await() } }

        assertEquals(1, fetches)
        assertEquals("Дюна: Часть вторая (кратко)", details.title)
    }

    @Test
    fun `details are fetched and stored in the requested language`() {
        val service = createService()
        val id = TmdbId.of(95396)

        runBlocking { service.details(MediaType.TV, id, Language.RU) }

        assertEquals(listOf(Language.RU), requestedLanguages)
        val saved = assertNotNull(titleRepository.findTitle(MediaType.TV, 95396))
        assertEquals(setOf(Language.RU), titleRepository.translations(saved.id).keys)
    }

    @Test
    fun `an empty database fetches details synchronously and stores the whole graph`() {
        val service = createService()
        val id = TmdbId.of(95396)

        val fetched = runBlocking { service.details(MediaType.TV, id, Language.EN) }
        assertEquals(1, fetches)
        assertEquals(richDetails(MediaType.TV, 95396), fetched)
        assertNotNull(titleRepository.findTitle(MediaType.TV, 95396))

        // Read the stored graph back without starting another background refresh.
        available = false
        val stored = runBlocking { service.details(MediaType.TV, id, Language.EN) }
        assertEquals(richDetails(MediaType.TV, 95396), stored)
        assertEquals(1, fetches)
    }

    @Test
    fun `stored details return at once while a background refresh updates them`() {
        val service = createService()
        val id = TmdbId.of(95396)
        runBlocking { service.details(MediaType.TV, id, Language.EN) }
        now = now.plusDays(1)
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val updated = richDetails(MediaType.TV, 95396).copy(title = "Разделение 2", voteAverage = 9.1)
        responder = { _, _ ->
            started.complete(Unit)
            release.await()
            updated
        }

        runBlocking {
            val update = async(start = CoroutineStart.UNDISPATCHED) {
                withTimeout(5_000) { service.updates.first() }
            }
            val returned = service.details(MediaType.TV, id, Language.EN)
            assertEquals("Разделение", returned.title)
            started.await()
            release.complete(Unit)
            assertEquals("tv:95396", update.await().key)
        }

        assertEquals(2, fetches)
        available = false
        val refreshed = runBlocking { service.details(MediaType.TV, id, Language.EN) }
        assertEquals("Разделение 2", refreshed.title)
        assertEquals(9.1, refreshed.voteAverage)
        assertEquals(2, fetches)
    }

    @Test
    fun `a failing background refresh does not break the returned details`() {
        val service = createService()
        val id = TmdbId.of(95396)
        runBlocking { service.details(MediaType.TV, id, Language.EN) }
        now = now.plusDays(1)
        val attempted = CompletableDeferred<Unit>()
        responder = { _, _ ->
            attempted.complete(Unit)
            throw TmdbUnreachableException("offline")
        }

        val returned = runBlocking { service.details(MediaType.TV, id, Language.EN) }
        runBlocking { withTimeout(5_000) { attempted.await() } }

        assertEquals(richDetails(MediaType.TV, 95396), returned)
    }

    @Test
    fun `repeated openings do not start parallel background refreshes`() {
        val service = createService()
        val id = TmdbId.of(95396)
        runBlocking { service.details(MediaType.TV, id, Language.EN) }
        now = now.plusDays(1)
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        responder = { _, _ ->
            started.complete(Unit)
            release.await()
            richDetails(MediaType.TV, 95396).copy(title = "Разделение 3")
        }

        runBlocking {
            val update = async(start = CoroutineStart.UNDISPATCHED) {
                withTimeout(5_000) { service.updates.first() }
            }
            assertEquals("Разделение", service.details(MediaType.TV, id, Language.EN).title)
            started.await()
            assertEquals("Разделение", service.details(MediaType.TV, id, Language.EN).title)
            assertEquals("Разделение", service.details(MediaType.TV, id, Language.EN).title)
            assertEquals(2, fetches, "only the first background refresh must be in flight")
            release.complete(Unit)
            assertEquals("tv:95396", update.await().key)
        }

        assertEquals(2, fetches)
    }
}
