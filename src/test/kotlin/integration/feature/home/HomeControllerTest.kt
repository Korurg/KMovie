package com.github.korurg.integration.feature.home

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.configuration.model.AppPaths
import com.github.korurg.configuration.model.TmdbConfig
import com.github.korurg.database.GenreRepository
import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TitleLinksRepository
import com.github.korurg.database.TitleStatusRepository
import com.github.korurg.database.TmdbPopularRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.tmdb.GenreRow
import com.github.korurg.feature.home.ContinueWatchingService
import com.github.korurg.feature.home.HomeService
import com.github.korurg.feature.home.ui.HomeStateHolder
import com.github.korurg.feature.tmdb.TmdbGenreService
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.client.TmdbClient
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.feature.tmdb.popular.PopularTmdbService
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.serialization.AppJson
import com.github.korurg.unit.shared.coroutines.testIoDispatcher
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
        val genres = GenreRepository(sql)
        // Both languages are already stored, so the screen's background genre refresh
        // has nothing to fetch and the tests stay offline.
        for (language in Language.ALL) {
            genres.replaceGenres(language, listOf(GenreRow(genreId = 1, name = "Action", media = MediaType.MOVIE)))
        }
        val configPath = directory.resolve("config.json")
        Files.writeString(
            configPath,
            AppJson.file.encodeToString(
                AppConfig.serializer(),
                AppConfig(paths = AppPaths(root = directory.toString()), tmdbConfig = TmdbConfig(apiKey = "key")),
            ),
        )
        configuration = ConfigurationService(AppJson.file, configPath)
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

    private fun setLanguage(language: Language) {
        configuration.save(
            appConfig = configuration.appConfig.copy(
                generalConfig = configuration.appConfig.generalConfig.copy(language = language),
            ),
        )
    }

    private fun holder(): HomeStateHolder {
        val popular = PopularTmdbService(
            fetchPopular = { media, language -> fetch(media, language) },
            titleRepository = TmdbTitleRepository(sql),
            popularRepository = TmdbPopularRepository(sql),
        )
        val tmdbService = TmdbService(
            client = TmdbClient(httpClient, AppJson.network),
            configuration = configuration,
            languageProvider = { configuration.appConfig.generalConfig.language },
        )
        val genreService = TmdbGenreService(tmdbService, GenreRepository(sql), scope)
        val continueWatching = ContinueWatchingService(
            WatchProgressRepository(sql),
            ReleaseTorrentRepository(sql),
            TitleLinksRepository(sql),
            TitleStatusRepository(sql),
            configuration,
        )
        val service = HomeService(
            continueWatchingService = continueWatching,
            tmdbService = tmdbService,
            popularService = popular,
            genreService = genreService,
            configurationService = configuration,
            isUnreachable = { it is TmdbUnreachableException },
        )
        return HomeStateHolder(service, scope)
    }

    @Test
    fun `a language switch clears the previous rails when the fetch fails`() {
        runBlocking {
            val holder = holder()
            holder.onScreenEntered()
            holder.state.first { it.popularLanguage == Language.EN && !it.popularLoading }
            assertEquals(listOf("movie 1"), holder.state.value.popularMovies.map { it.title })

            fetch = { _, _ -> throw TmdbUnreachableException("offline") }
            setLanguage(Language.RU)
            val state = holder.state.first {
                it.popularError == MessageKey.TMDB_UNREACHABLE && !it.popularLoading
            }

            assertTrue(state.popularMovies.isEmpty())
            assertTrue(state.popularSeries.isEmpty())
            assertEquals(MessageKey.TMDB_UNREACHABLE, state.popularError)
            assertEquals(Language.EN, state.popularLanguage)
            holder.onScreenExited()
        }
    }

    @Test
    fun `the error stays until a retry succeeds`() {
        runBlocking {
            setLanguage(Language.RU)
            val holder = holder()
            fetch = { _, _ -> throw IOException("offline") }
            holder.onScreenEntered()
            holder.state.first { it.popularError == MessageKey.TMDB_POPULAR_FAILED && !it.popularLoading }
            assertEquals(MessageKey.TMDB_POPULAR_FAILED, holder.state.value.popularError)

            // The retry is still failing: the error must stay visible during the attempt.
            val retryStarted = CompletableDeferred<Unit>()
            val releaseRetry = CompletableDeferred<Unit>()
            fetch = { _, _ ->
                retryStarted.complete(Unit)
                releaseRetry.await()
                throw IOException("offline")
            }
            holder.onPopularRetry()
            retryStarted.await()
            assertEquals(MessageKey.TMDB_POPULAR_FAILED, holder.state.value.popularError)
            releaseRetry.complete(Unit)
            holder.state.first { !it.popularLoading }
            assertEquals(MessageKey.TMDB_POPULAR_FAILED, holder.state.value.popularError)

            fetch = { media, _ -> listOf(title(media, 2)) }
            holder.onPopularRetry()
            val state = holder.state.first {
                it.popularLanguage == Language.RU && !it.popularLoading && it.popularError == null
            }

            assertNull(state.popularError)
            assertEquals(Language.RU, state.popularLanguage)
            assertNotNull(state.popularMovies.firstOrNull())
            holder.onScreenExited()
        }
    }

    @Test
    fun `a stale load finishing later does not overwrite the newer language`() {
        runBlocking {
            setLanguage(Language.EN)
            val holder = holder()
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
            holder.onScreenEntered()
            firstStarted.await()
            setLanguage(Language.RU)
            holder.state.first { it.popularLanguage == Language.RU && !it.popularLoading }
            releaseFirst.complete(Unit)
            delay(200)

            val state = holder.state.value
            assertEquals(Language.RU, state.popularLanguage)
            assertEquals(
                listOf("movie 2", "tv 2"),
                state.popularMovies.map { it.title } + state.popularSeries.map { it.title },
            )
            assertFalse(state.popularLoading)
            holder.onScreenExited()
        }
    }
}
