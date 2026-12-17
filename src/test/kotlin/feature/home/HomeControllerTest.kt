package com.github.korurg.feature.home

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.configuration.model.AppPaths
import com.github.korurg.configuration.model.TmdbConfig
import com.github.korurg.database.GenreRepository
import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.TmdbPopularCacheRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.title.ui.TmdbState
import com.github.korurg.feature.tmdb.TmdbGenreLoader
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.api.TmdbClient
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.feature.tmdb.popular.PopularTmdbService
import com.github.korurg.shared.coroutines.testIoDispatcher
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.ui.MessageKey
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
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
import java.io.IOException
import java.nio.file.Files
import kotlin.io.path.absolutePathString
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The home popular pipeline: a language switch never leaves the previous language's
 * rails on screen, and failure is surfaced instead of silently looking like success.
 */
class HomeControllerTest {

    private val directory = Files.createTempDirectory("kmovie-home-controller")
    private val databasePath = directory.resolve("kmovie.db")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
            connectionInitSql = "PRAGMA foreign_keys = ON"
        },
    )

    private val sql: KSqlClient
    private val configuration: ConfigurationService
    private val httpClient = HttpClient(OkHttp)
    private val ioDispatcher = testIoDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val tmdbState = TmdbState()

    private var fetch: suspend (MediaType, Language) -> List<TmdbTitle> = { media, _ ->
        listOf(title(media, 1))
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
        val configPath = directory.resolve("config.json")
        Files.writeString(
            configPath,
            json.encodeToString(
                AppConfig.serializer(),
                AppConfig(paths = AppPaths(root = directory.toString()), tmdbConfig = TmdbConfig(apiKey = "key")),
            ),
        )
        configuration = ConfigurationService(json, configPath)
    }

    @AfterTest
    fun cleanUp() {
        scope.cancel()
        httpClient.close()
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    private fun title(type: MediaType, index: Int) = TmdbTitle(
        id = TmdbId.of(index.toLong()),
        type = type,
        title = "${type.apiValue} $index",
        originalTitle = null,
        overview = "",
        posterPath = null,
        backdropPath = null,
        releaseYear = 2024,
        voteAverage = 7.0,
        voteCount = 1,
        genreIds = emptyList(),
    )

    private fun controller(): HomeController {
        val popular = PopularTmdbService(
            fetchPopular = { media, language -> fetch(media, language) },
            repository = TmdbPopularCacheRepository(sql),
            json = json,
        )
        val tmdbService = TmdbService(
            client = TmdbClient(httpClient, json),
            configuration = configuration,
            languageProvider = { Language.RU },
        )
        val genreLoader = TmdbGenreLoader(tmdbService, GenreRepository(sql), scope)
        val feed =
            ContinueWatchingFeed(
                WatchProgressRepository(sql),
                ReleaseTorrentRepository(sql),
                TitleRepository(sql),
                language = { Language.RU },
            )
        return HomeController(feed, tmdbService, popular, genreLoader, tmdbState)
    }

    @Test
    fun `a language switch clears the previous rails when the fetch fails`() {
        runBlocking {
            val controller = controller()
            controller.loadPopular(Language.EN)
            assertEquals(listOf("movie 1"), tmdbState.popularMovies.map { it.title })

            fetch = { _, _ -> throw TmdbUnreachableException("offline") }
            controller.loadPopular(Language.RU)

            assertTrue(tmdbState.popularMovies.isEmpty())
            assertTrue(tmdbState.popularSeries.isEmpty())
            assertEquals(MessageKey.TMDB_UNREACHABLE, tmdbState.popularError)
            assertEquals(Language.EN, tmdbState.popularLanguage)
        }
    }

    @Test
    fun `the error stays until a retry succeeds`() {
        runBlocking {
            val controller = controller()
            fetch = { _, _ -> throw IOException("offline") }
            controller.loadPopular(Language.RU)
            assertEquals(MessageKey.TMDB_POPULAR_FAILED, tmdbState.popularError)

            // The retry is still failing: the error must stay visible during the attempt.
            controller.loadPopular(Language.RU)
            assertEquals(MessageKey.TMDB_POPULAR_FAILED, tmdbState.popularError)

            fetch = { media, _ -> listOf(title(media, 2)) }
            controller.loadPopular(Language.RU)

            assertNull(tmdbState.popularError)
            assertEquals(Language.RU, tmdbState.popularLanguage)
            assertNotNull(tmdbState.popularMovies.firstOrNull())
        }
    }

    @Test
    fun `a stale load finishing later does not overwrite the newer language`() {
        runBlocking {
            val controller = controller()
            val firstStarted = CompletableDeferred<Unit>()
            val releaseFirst = CompletableDeferred<Unit>()
            fetch = { media, language ->
                if (language == Language.EN) {
                    firstStarted.complete(Unit)
                    releaseFirst.await()
                    listOf(title(media, 1))
                } else {
                    listOf(title(media, 2))
                }
            }
            val stale = launch(ioDispatcher) { controller.loadPopular(Language.EN) }
            firstStarted.await()
            controller.loadPopular(Language.RU)
            releaseFirst.complete(Unit)
            stale.join()

            assertEquals(Language.RU, tmdbState.popularLanguage)
            assertEquals(
                listOf("movie 2", "tv 2"),
                tmdbState.popularMovies.map { it.title } + tmdbState.popularSeries.map { it.title },
            )
            assertFalse(tmdbState.popularLoading)
        }
    }
}
