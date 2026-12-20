package com.github.korurg.integration.feature.tmdb

import com.github.korurg.database.TmdbPopularCacheRepository
import com.github.korurg.database.domain.POPULAR_TTL_MILLIS
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.feature.tmdb.popular.PopularTmdbService
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.serialization.AppJson
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.CancellationException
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
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The popular rails are served from the database: the network is asked once per three
 * days, a fresh cache is never refetched, and a failed refresh keeps the stale list
 * instead of emptying the screen.
 */
class PopularTmdbServiceTest {

    private val directory = Files.createTempDirectory("kmovie-popular")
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
    private val repository: TmdbPopularCacheRepository
    private val json = AppJson.cache

    private var fetches = 0
    private var failure: Throwable? = null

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
        repository = TmdbPopularCacheRepository(sql)
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    /** A service whose "network" answers from a counter, so calls are countable. */
    private fun createService(): PopularTmdbService = PopularTmdbService(
        fetchPopular = { media, _ ->
            fetches++
            failure?.let { throw it }
            listOf(title(media, fetches))
        },
        repository = repository,
        json = json,
    )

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

    @Test
    fun `the first call fetches and the second reads the cache`() {
        val service = createService()

        assertEquals(listOf("movie 1"), runBlocking { service.popular(MediaType.MOVIE, Language.EN) }.map { it.title })
        assertEquals(listOf("movie 1"), runBlocking { service.popular(MediaType.MOVIE, Language.EN) }.map { it.title })

        assertEquals(1, fetches, "a fresh cache must not be refetched")
    }

    @Test
    fun `each media type has its own entry`() {
        val service = createService()

        runBlocking { service.popular(MediaType.MOVIE, Language.EN) }
        runBlocking { service.popular(MediaType.TV, Language.EN) }

        assertEquals(2, fetches)
        assertNotNull(repository.find(MediaType.MOVIE, Language.EN))
        assertNotNull(repository.find(MediaType.TV, Language.EN))
    }

    @Test
    fun `an expired cache is refreshed`() {
        val service = createService()
        runBlocking { service.popular(MediaType.MOVIE, Language.EN) }
        // Age the row past the TTL instead of waiting three days.
        repository.save(
            MediaType.MOVIE,
            Language.EN,
            repository.find(MediaType.MOVIE, Language.EN)!!.payload,
            System.currentTimeMillis() - POPULAR_TTL_MILLIS - 1,
        )

        runBlocking { service.popular(MediaType.MOVIE, Language.EN) }

        assertEquals(2, fetches)
    }

    @Test
    fun `each language has its own list`() {
        val service = createService()
        runBlocking { service.popular(MediaType.MOVIE, Language.EN) }

        // A language switch must not reuse the English payload.
        runBlocking { service.popular(MediaType.MOVIE, Language.RU) }
        runBlocking { service.popular(MediaType.MOVIE, Language.RU) }

        assertEquals(2, fetches, "Russian is fetched once and then cached on its own")
        assertNotNull(repository.find(MediaType.MOVIE, Language.RU))
    }

    @Test
    fun `a failed refresh keeps the stale list`() {
        val service = createService()
        runBlocking { service.popular(MediaType.MOVIE, Language.EN) }
        repository.save(
            MediaType.MOVIE,
            Language.EN,
            repository.find(MediaType.MOVIE, Language.EN)!!.payload,
            System.currentTimeMillis() - POPULAR_TTL_MILLIS - 1,
        )
        failure = IOException("offline")

        val titles = runBlocking { service.popular(MediaType.MOVIE, Language.EN) }

        assertEquals(listOf("movie 1"), titles.map { it.title })
        assertTrue(fetches >= 2)
    }

    @Test
    fun `a failed fetch without a cached list is reported, not returned empty`() {
        val service = createService()
        failure = IOException("offline")

        assertFailsWith<IOException> {
            runBlocking { service.popular(MediaType.MOVIE, Language.RU) }
        }
    }

    @Test
    fun `cancellation is not turned into a cached fallback`() {
        val service = PopularTmdbService(
            fetchPopular = { _, _ -> throw CancellationException("cancelled") },
            repository = repository,
            json = json,
        )

        assertFailsWith<CancellationException> {
            runBlocking { service.popular(MediaType.MOVIE, Language.RU) }
        }
    }
}
