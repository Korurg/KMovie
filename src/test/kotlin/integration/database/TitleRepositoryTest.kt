package com.github.korurg.integration.database

import com.github.korurg.database.GenreRepository
import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TitleKeys
import com.github.korurg.database.TitleLinksRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.database.domain.GenreRow
import com.github.korurg.database.domain.ReleaseRecord
import com.github.korurg.database.domain.ReleaseSaveRequest
import com.github.korurg.database.domain.TitleRecord
import com.github.korurg.database.domain.TitleSaveRequest
import com.github.korurg.database.domain.TitleTranslation
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.video.VideoQuality
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import liquibase.Contexts
import liquibase.LabelExpression
import liquibase.Liquibase
import liquibase.database.DatabaseFactory
import liquibase.database.jvm.JdbcConnection
import liquibase.resource.ClassLoaderResourceAccessor
import org.babyfish.jimmer.sql.dialect.SQLiteDialect
import org.babyfish.jimmer.sql.kt.newKSqlClient
import org.babyfish.jimmer.sql.runtime.ConnectionManager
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
 * TMDB persistence against the real changelog: titles deduplicate by media type and
 * TMDB id, name and description live in a per-language translation table, genres are
 * replaced wholesale per language, and a release links to the title it was picked for.
 */
class TitleRepositoryTest {

    private val directory = Files.createTempDirectory("kmovie-tmdb")
    private val databasePath = directory.resolve("kmovie.db")

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
            connectionInitSql = "PRAGMA foreign_keys = ON"
        },
    )

    private val repository: TitleRepository
    private val links: TitleLinksRepository
    private val genres: GenreRepository
    private val tmdbTitles: TmdbTitleRepository

    init {
        dataSource.connection.use { connection ->
            val database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(JdbcConnection(connection))
            Liquibase("db/changelog/db.changelog-master.yaml", ClassLoaderResourceAccessor(), database)
                .use { it.update(Contexts(), LabelExpression()) }
        }
        val client = newKSqlClient {
            setDialect(SQLiteDialect())
            setConnectionManager(ConnectionManager.simpleConnectionManager(dataSource))
        }
        repository = TitleRepository(client)
        links = TitleLinksRepository(client)
        genres = GenreRepository(client)
        tmdbTitles = TmdbTitleRepository(client)
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    private fun saveTitle(
        mediaType: MediaType = MediaType.MOVIE,
        tmdbId: Long = 693134,
        title: String = "Дюна: Часть вторая",
        language: Language = Language.RU,
    ) = repository.saveTitle(
        TitleSaveRequest(
            mediaType = mediaType,
            tmdbId = tmdbId,
            translation = TitleTranslation(
                language = language,
                title = title,
                originalTitle = "Dune: Part Two",
                overview = "overview",
            ),
            posterPath = "/poster.jpg",
            backdropPath = "/backdrop.jpg",
            releaseYear = 2024,
            voteAverage = 8.1,
        ),
    )

    private fun translatedTitle(title: TitleRecord, language: Language = Language.RU): String? =
        links.translations(title.id)[language]?.name

    @Test
    fun `saving the same title twice keeps one row`() {
        val first = saveTitle()
        val second = saveTitle(title = "Dune: Part Two")

        assertEquals(first.id, second.id)
        assertEquals("Dune: Part Two", translatedTitle(second))
        assertEquals(1, links.translations(second.id).size)
        assertTrue(first.id > 0, "a new title must get a generated id, got ${first.id}")
    }

    @Test
    fun `a release-born title gains its TMDB link and keeps its release`() {
        val title = repository.saveReleaseTitle(MediaType.MOVIE, "Dune", 2024)
        val release = saveRelease("magnet:dune-release")
        links.linkRelease(title, release)
        assertTrue(title.releaseBorn)
        assertEquals("Dune", links.translation(title.id, Language.RU)?.name)

        repository.attachTmdbId(title, 693134)
        val linked = saveTitle()

        assertEquals(title.id, linked.id)
        assertEquals(693134L, repository.tmdbId(title.id))
        assertEquals("/poster.jpg", linked.posterPath)
        assertFalse(linked.releaseBorn)
        assertEquals(listOf(release.id), links.linkedReleases(linked).map { it.id })
        assertEquals("Dune", links.translation(title.id, Language.EN)?.name)
        assertEquals("Дюна: Часть вторая", links.translation(title.id, Language.RU)?.name)
    }

    @Test
    fun `TMDB fields and translations are read from the linked TMDB title`() {
        val title = saveTitle()

        val stored = assertNotNull(repository.titleById(title.id))
        assertEquals("/poster.jpg", stored.posterPath)
        assertEquals("/backdrop.jpg", stored.backdropPath)
        assertEquals(8.1, stored.voteAverage)
        assertEquals(2024, stored.releaseYear)
        val tmdb = assertNotNull(tmdbTitles.findTitle(MediaType.MOVIE, 693134))
        assertEquals("/poster.jpg", tmdb.posterPath)
        assertEquals("Дюна: Часть вторая", tmdbTitles.translation(tmdb.id, Language.RU)?.title)
        assertEquals(0, rowCount("title_translation"))
        assertEquals(0, rowCount("title_external_id"))
        assertNull(legacyPosterPath(title.id))
    }

    @Test
    fun `a release-born title uses its release name as fallback`() {
        val title = repository.saveReleaseTitle(MediaType.MOVIE, "Sintel", 2010)

        assertEquals("Sintel", links.translation(title.id, Language.RU)?.name)
        assertEquals("Sintel", links.translations(title.id)[Language.FALLBACK]?.name)
        assertNull(links.translation(title.id, Language.RU)?.overview)
    }

    @Test
    fun `a movie and a series may share the TMDB id`() {
        val movie = saveTitle(mediaType = MediaType.MOVIE, tmdbId = 1234)
        val series = saveTitle(mediaType = MediaType.TV, tmdbId = 1234, title = "Series 1234")

        assertTrue(movie.id != series.id)
        assertEquals(
            MediaType.MOVIE,
            assertNotNull(
                repository.byExternalId(TitleKeys.EXTERNAL_SOURCE_TMDB, MediaType.MOVIE, "1234"),
            ).mediaType,
        )
        assertEquals(
            "Series 1234",
            translatedTitle(
                assertNotNull(
                    repository.byExternalId(TitleKeys.EXTERNAL_SOURCE_TMDB, MediaType.TV, "1234"),
                ),
            ),
        )
    }

    @Test
    fun `a second language is stored next to the first`() {
        val title = saveTitle(title = "Дюна: Часть вторая", language = Language.RU)

        links.saveTranslation(
            title.id,
            TitleTranslation(
                language = Language.EN,
                title = "Dune: Part Two",
                originalTitle = "Dune: Part Two",
                overview = "overview",
            ),
        )

        val translations = links.translations(title.id)

        assertEquals(setOf(Language.RU, Language.EN), translations.keys)
        assertEquals("Дюна: Часть вторая", translations.getValue(Language.RU).name)
        assertEquals("Dune: Part Two", translations.getValue(Language.EN).name)
    }

    @Test
    fun `recent titles are ordered by the last update`() {
        val movie = saveTitle(mediaType = MediaType.MOVIE, tmdbId = 1, title = "First")
        Thread.sleep(2)
        saveTitle(mediaType = MediaType.MOVIE, tmdbId = 2, title = "Second")

        val recent = repository.recentTitles()

        assertEquals(listOf(2L, 1L), recent.map { repository.tmdbId(it.id) })
        // Updating the first title moves it to the front without adding a row.
        Thread.sleep(2)
        saveTitle(mediaType = MediaType.MOVIE, tmdbId = 1, title = "First")
        assertEquals(1L, repository.tmdbId(repository.recentTitles().first().id))
        assertEquals(2, repository.recentTitles().size)
        assertEquals(movie.id, repository.byExternalId(TitleKeys.EXTERNAL_SOURCE_TMDB, MediaType.MOVIE, "1")?.id)
    }

    @Test
    fun `genres are stored per language and replaced on reload`() {
        genres.replaceGenres(
            Language.EN,
            listOf(
                GenreRow(28, "Action", MediaType.MOVIE),
                GenreRow(10759, "Action & Adventure", MediaType.TV),
            ),
        )
        genres.replaceGenres(Language.RU, listOf(GenreRow(28, "Боевик", MediaType.MOVIE)))

        assertEquals(mapOf(28 to "Action", 10759 to "Action & Adventure"), genres.genres(Language.EN))
        assertEquals(mapOf(28 to "Боевик"), genres.genres(Language.RU))
        assertEquals(2, genres.genreCount(Language.EN))
        assertEquals(1, genres.genreCount(Language.RU))
        assertEquals(listOf("Action"), genres.genresByMedia(Language.EN, MediaType.MOVIE).map { it.name })

        // A reload of one language must not touch the other.
        genres.replaceGenres(Language.EN, listOf(GenreRow(28, "Action (new)", MediaType.MOVIE)))

        assertEquals(mapOf(28 to "Action (new)"), genres.genres(Language.EN))
        assertEquals(mapOf(28 to "Боевик"), genres.genres(Language.RU))
    }

    @Test
    fun `release link is idempotent and joins back to the title`() {
        val title = saveTitle()
        val release = saveRelease("magnet:dune")

        links.linkRelease(title, release)
        links.linkRelease(title, release)

        assertEquals(title.id, assertNotNull(links.titlesByReleaseIds(listOf(release.id))[release.id]).id)
        assertEquals(1, links.linkedReleases(title).size)
    }

    @Test
    fun `unknown release has no title`() {
        assertNull(links.linkByReleaseId(999))
        assertTrue(links.titlesByReleaseIds(listOf(999)).isEmpty())
        assertTrue(links.titlesByReleaseIds(emptyList()).isEmpty())
    }

    @Test
    fun `genres are visible for the requested language only`() {
        genres.replaceGenres(Language.EN, listOf(GenreRow(28, "Action", MediaType.MOVIE)))
        genres.replaceGenres(Language.RU, listOf(GenreRow(28, "Боевик", MediaType.MOVIE)))

        assertEquals("Action", genres.genres(Language.EN).getValue(28))
        assertEquals("Боевик", genres.genres(Language.RU).getValue(28))
        assertTrue(genres.genres(Language.FALLBACK).isNotEmpty())
    }

    private fun rowCount(table: String): Int = dataSource.connection.use { connection ->
        connection.createStatement().use { statement ->
            statement.executeQuery("SELECT COUNT(*) FROM $table").use { rows ->
                rows.next()
                rows.getInt(1)
            }
        }
    }

    private fun legacyPosterPath(titleId: Long): String? = dataSource.connection.use { connection ->
        connection.prepareStatement("SELECT poster_path FROM title WHERE id = ?").use { statement ->
            statement.setLong(1, titleId)
            statement.executeQuery().use { rows ->
                rows.next()
                rows.getString(1)
            }
        }
    }

    private fun saveRelease(key: String): ReleaseRecord {
        val releaseRepository = ReleaseTorrentRepository(
            newKSqlClient {
                setDialect(SQLiteDialect())
                setConnectionManager(ConnectionManager.simpleConnectionManager(dataSource))
            },
        )
        return releaseRepository.saveRelease(
            ReleaseSaveRequest(
                releaseKey = key,
                title = "Dune: Part Two 2024",
                tracker = "rutracker",
                category = "movie",
                sizeBytes = 1024,
                quality = VideoQuality.P2160,
                seeders = 10,
                peers = 1,
                publishedAt = null,
                releaseLink = key,
            ),
        )
    }
}
