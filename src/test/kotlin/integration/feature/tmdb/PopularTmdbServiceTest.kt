package com.github.korurg.integration.feature.tmdb

import com.github.korurg.database.TmdbPopularRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.database.domain.tmdb.POPULAR_TTL_MILLIS
import com.github.korurg.database.domain.tmdb.TmdbTitleSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbTitleTranslation
import com.github.korurg.database.entity.tmdb.TmdbPopular
import com.github.korurg.database.entity.tmdb.fetchedAt
import com.github.korurg.database.entity.tmdb.id
import com.github.korurg.database.entity.tmdb.language
import com.github.korurg.database.entity.tmdb.media
import com.github.korurg.database.entity.tmdb.tmdbTitle
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.feature.tmdb.popular.PopularTmdbService
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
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
import org.babyfish.jimmer.sql.kt.ast.expression.eq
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The popular rails are stored in `tmdb_popular` and their titles in the normalized
 * TMDB tables: the network is asked once per three days, a fresh cache is never
 * refetched, and a failed refresh keeps the stale list instead of emptying the screen.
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
    private val titleRepository: TmdbTitleRepository
    private val popularRepository: TmdbPopularRepository

    private var fetches = 0
    private var failure: Throwable? = null
    private var responder: (MediaType, Language, Int) -> List<TmdbTitle> = { media, _, index ->
        listOf(title(media, index))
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
        popularRepository = TmdbPopularRepository(sql)
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    /** A service whose "network" answers from a counter, so calls are countable. */
    private fun createService(): PopularTmdbService = PopularTmdbService(
        fetchPopular = { media, language ->
            fetches++
            failure?.let { throw it }
            responder(media, language, fetches)
        },
        popularRepository = popularRepository,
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

    private fun richTitle(type: MediaType, index: Int) = TmdbTitle(
        id = TmdbId.of(index.toLong()),
        type = type,
        title = "${type.apiValue} $index",
        originalTitle = "Original $index",
        overview = "Overview $index",
        posterPath = "/poster.jpg",
        backdropPath = "/backdrop.jpg",
        releaseYear = 2024,
        voteAverage = 7.5,
        voteCount = 10,
        genreIds = listOf(28, 878),
    )

    /** Ages one row of the list past the TTL, leaving its siblings fresh. */
    private fun ageFirstRow(media: MediaType, language: Language, fetchedAt: Long) {
        val first = popularRepository.rows(media, language).first()
        val row = sql.createQuery(TmdbPopular::class) {
            where(table.tmdbTitle.id eq first.titleId)
            where(table.media eq media)
            where(table.language eq language)
            select(table)
        }.fetchOneOrNull() ?: error("no popular row for ${first.title}")
        sql.save(
            TmdbPopular {
                id = row.id
                tmdbTitle { id = row.tmdbTitle.id }
                this.media = row.media
                this.language = row.language
                position = row.position
                this.fetchedAt = fetchedAt
            },
        )
    }

    @Test
    fun `the first call fetches and the second reads the stored list`() {
        responder = { media, _, index -> listOf(richTitle(media, index)) }
        val service = createService()

        val first = runBlocking { service.popular(MediaType.MOVIE, Language.EN) }
        val second = runBlocking { service.popular(MediaType.MOVIE, Language.EN) }

        assertEquals(1, fetches, "a fresh list must not be refetched")
        assertEquals(first, second)
        val card = second.single()
        assertEquals("movie 1", card.title)
        assertEquals("Original 1", card.originalTitle)
        assertEquals("Overview 1", card.overview)
        assertEquals("/poster.jpg", card.posterPath)
        assertEquals("/backdrop.jpg", card.backdropPath)
        assertEquals(2024, card.releaseYear)
        assertEquals(7.5, card.voteAverage)
        assertEquals(10, card.voteCount)
        assertEquals(listOf(28, 878), card.genreIds)
    }

    @Test
    fun `each media type has its own entry`() {
        val service = createService()

        runBlocking { service.popular(MediaType.MOVIE, Language.EN) }
        runBlocking { service.popular(MediaType.TV, Language.EN) }

        assertEquals(2, fetches)
        assertTrue(popularRepository.rows(MediaType.MOVIE, Language.EN).isNotEmpty())
        assertTrue(popularRepository.rows(MediaType.TV, Language.EN).isNotEmpty())
    }

    @Test
    fun `any stale row refreshes the whole list`() {
        responder = { media, _, fetch -> listOf(title(media, fetch * 10 + 1), title(media, fetch * 10 + 2)) }
        val service = createService()
        runBlocking { service.popular(MediaType.MOVIE, Language.EN) }
        // Age only one of the two rows: the list is stale if any row is older than the TTL.
        ageFirstRow(MediaType.MOVIE, Language.EN, System.currentTimeMillis() - POPULAR_TTL_MILLIS - 1)

        val refreshed = runBlocking { service.popular(MediaType.MOVIE, Language.EN) }

        assertEquals(2, fetches)
        assertEquals(listOf("movie 21", "movie 22"), refreshed.map { it.title })
    }

    @Test
    fun `each language has its own list`() {
        val service = createService()
        runBlocking { service.popular(MediaType.MOVIE, Language.EN) }

        // A language switch must not reuse the English rows.
        runBlocking { service.popular(MediaType.MOVIE, Language.RU) }
        runBlocking { service.popular(MediaType.MOVIE, Language.RU) }

        assertEquals(2, fetches, "Russian is fetched once and then stored on its own")
        assertTrue(popularRepository.rows(MediaType.MOVIE, Language.RU).isNotEmpty())
    }

    @Test
    fun `refresh replaces only its popular rows and keeps titles`() {
        responder = { media, _, fetch -> listOf(title(media, fetch * 10 + 1), title(media, fetch * 10 + 2)) }
        val service = createService()
        runBlocking { service.popular(MediaType.MOVIE, Language.EN) }
        runBlocking { service.popular(MediaType.TV, Language.EN) }
        runBlocking { service.popular(MediaType.MOVIE, Language.RU) }
        val tvRowsBefore = popularRepository.rows(MediaType.TV, Language.EN).map { it.titleId to it.position }
        val ruRowsBefore = popularRepository.rows(MediaType.MOVIE, Language.RU).map { it.titleId to it.position }

        responder = { media, _, _ -> listOf(title(media, 99)) }
        runBlocking { service.popular(MediaType.MOVIE, Language.EN, force = true) }

        val englishRows = popularRepository.rows(MediaType.MOVIE, Language.EN)
        assertEquals(listOf("movie 99"), englishRows.map { it.translation?.title })
        assertTrue(englishRows.none { it.title.tmdbId == 11L || it.title.tmdbId == 12L })
        val tvRowsAfter = popularRepository.rows(MediaType.TV, Language.EN).map { it.titleId to it.position }
        val ruRowsAfter = popularRepository.rows(MediaType.MOVIE, Language.RU).map { it.titleId to it.position }
        assertEquals(tvRowsBefore, tvRowsAfter)
        assertEquals(ruRowsBefore, ruRowsAfter)
        assertNotNull(titleRepository.findTitle(MediaType.MOVIE, 11))
        assertNotNull(titleRepository.findTitle(MediaType.MOVIE, 12))

        service.invalidate(MediaType.MOVIE)

        assertTrue(popularRepository.rows(MediaType.MOVIE, Language.EN).isEmpty())
        assertTrue(popularRepository.rows(MediaType.MOVIE, Language.RU).isEmpty())
        assertTrue(popularRepository.rows(MediaType.TV, Language.EN).isNotEmpty())
        assertNotNull(titleRepository.findTitle(MediaType.MOVIE, 11))
        assertNotNull(titleRepository.findTitle(MediaType.MOVIE, 99))
    }

    @Test
    fun `a failed refresh keeps the stale list`() {
        val service = createService()
        runBlocking { service.popular(MediaType.MOVIE, Language.EN) }
        ageFirstRow(MediaType.MOVIE, Language.EN, System.currentTimeMillis() - POPULAR_TTL_MILLIS - 1)
        failure = IOException("offline")

        val titles = runBlocking { service.popular(MediaType.MOVIE, Language.EN) }

        assertEquals(listOf("movie 1"), titles.map { it.title })
        assertEquals(2, fetches)
    }

    @Test
    fun `a failed fetch without a stored list is reported, not returned empty`() {
        val service = createService()
        failure = IOException("offline")

        assertFailsWith<IOException> {
            runBlocking { service.popular(MediaType.MOVIE, Language.RU) }
        }
    }

    @Test
    fun `cancellation is not turned into a stale fallback`() {
        val service = createService()
        runBlocking { service.popular(MediaType.MOVIE, Language.EN) }
        ageFirstRow(MediaType.MOVIE, Language.EN, System.currentTimeMillis() - POPULAR_TTL_MILLIS - 1)
        val cancelling = PopularTmdbService(
            fetchPopular = { _, _ -> throw CancellationException("cancelled") },
            popularRepository = popularRepository,
        )

        assertFailsWith<CancellationException> {
            runBlocking { cancelling.popular(MediaType.MOVIE, Language.EN) }
        }
    }

    @Test
    fun `savePopular rolls back titles and rows when the popular insert fails`() {
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.execute(
                    "CREATE TRIGGER fail_popular BEFORE INSERT ON tmdb_popular " +
                        "BEGIN SELECT RAISE(ABORT, 'popular write failed'); END",
                )
            }
        }
        val tmdbId = 777002L

        assertFailsWith<Exception> {
            popularRepository.savePopular(
                media = MediaType.MOVIE,
                language = Language.EN,
                requests = listOf(
                    TmdbTitleSaveRequest(
                        mediaType = MediaType.MOVIE,
                        tmdbId = tmdbId,
                        translation = TmdbTitleTranslation(Language.EN, "Broken popular"),
                    ),
                ),
                now = 1_000,
            )
        }

        assertTrue(popularRepository.rows(MediaType.MOVIE, Language.EN).isEmpty())
        assertNull(titleRepository.findTitle(MediaType.MOVIE, tmdbId))
    }
}
