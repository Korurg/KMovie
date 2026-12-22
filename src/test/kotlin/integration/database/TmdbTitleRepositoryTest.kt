package com.github.korurg.integration.database

import com.github.korurg.database.GenreRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.database.domain.tmdb.GenreRow
import com.github.korurg.database.domain.tmdb.TmdbCastRecord
import com.github.korurg.database.domain.tmdb.TmdbCompanyRecord
import com.github.korurg.database.domain.tmdb.TmdbCountryRecord
import com.github.korurg.database.domain.tmdb.TmdbCrewRecord
import com.github.korurg.database.domain.tmdb.TmdbEpisodeSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbSeasonSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbSpokenLanguageRecord
import com.github.korurg.database.domain.tmdb.TmdbTitleRelations
import com.github.korurg.database.domain.tmdb.TmdbTitleSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbTitleTranslation
import com.github.korurg.database.translations
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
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
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * TMDB title persistence against the real changelog: deduplication by media type and
 * TMDB id, translations per language, and idempotent genre links.
 */
class TmdbTitleRepositoryTest {

    private val directory = Files.createTempDirectory("kmovie-tmdb-title")
    private val databasePath = directory.resolve("kmovie.db")

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
            connectionInitSql = "PRAGMA foreign_keys = ON"
        },
    )

    private val repository: TmdbTitleRepository
    private val genres: GenreRepository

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
        repository = TmdbTitleRepository(client)
        genres = GenreRepository(client)
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    private fun saveTitle(
        mediaType: MediaType = MediaType.MOVIE,
        tmdbId: Long = 693134,
        language: Language = Language.RU,
        title: String = "Дюна: Часть вторая",
        genreIds: List<Int>? = null,
    ) = repository.saveTitle(
        TmdbTitleSaveRequest(
            mediaType = mediaType,
            tmdbId = tmdbId,
            translation = TmdbTitleTranslation(
                language = language,
                title = title,
                originalTitle = "Dune: Part Two",
                overview = "overview",
                tagline = "tagline",
            ),
            genreIds = genreIds,
            originalLanguage = "en",
            posterPath = "/poster.jpg",
            backdropPath = "/backdrop.jpg",
            releaseDate = "2024-02-27",
            voteAverage = 8.1,
            voteCount = 100,
        ),
    )

    @Test
    fun `saving the same title twice keeps one row and its translations`() {
        val first = saveTitle(language = Language.RU, title = "Дюна: Часть вторая")
        val second = saveTitle(language = Language.EN, title = "Dune: Part Two")

        assertEquals(first.id, second.id)
        assertEquals(first.tmdbId, second.tmdbId)
        val translations = repository.translations(second.id)
        assertEquals(setOf(Language.RU, Language.EN), translations.keys)
        assertEquals("Дюна: Часть вторая", translations.getValue(Language.RU).title)
        assertEquals("Dune: Part Two", translations.getValue(Language.EN).title)
        assertEquals("Dune: Part Two", repository.translation(second.id, Language.EN)?.originalTitle)
        assertTrue(first.id > 0)
    }

    @Test
    fun `a movie and a series may share the TMDB id`() {
        val movie = saveTitle(mediaType = MediaType.MOVIE, tmdbId = 1234)
        val series = saveTitle(mediaType = MediaType.TV, tmdbId = 1234, title = "Series 1234")

        assertNotEquals(movie.id, series.id)
        assertEquals(MediaType.MOVIE, assertNotNull(repository.findTitle(MediaType.MOVIE, 1234)).mediaType)
        assertEquals(MediaType.TV, assertNotNull(repository.findTitle(MediaType.TV, 1234)).mediaType)
        assertEquals("Series 1234", repository.translation(series.id, Language.RU)?.title)
    }

    @Test
    fun `a partial summary save keeps the fields already fetched`() {
        val saved = saveTitle()
        repository.saveTitle(
            TmdbTitleSaveRequest(
                mediaType = MediaType.MOVIE,
                tmdbId = saved.tmdbId,
                translation = TmdbTitleTranslation(Language.RU, "Дюна"),
                posterPath = null,
                voteAverage = null,
            ),
        )

        val stored = assertNotNull(repository.findTitle(MediaType.MOVIE, saved.tmdbId))
        assertEquals("/poster.jpg", stored.posterPath)
        assertEquals(8.1, stored.voteAverage)
        assertEquals("Дюна", repository.translation(saved.id, Language.RU)?.title)
        assertEquals("overview", repository.translation(saved.id, Language.RU)?.overview)
    }

    @Test
    fun `a missing language falls back to English`() {
        val saved = saveTitle(language = Language.EN, title = "Dune: Part Two")

        assertEquals("Dune: Part Two", repository.translation(saved.id, Language.RU)?.title)
        assertTrue(repository.translations(saved.id).keys == setOf(Language.EN))
    }

    @Test
    fun `genres are linked, replaced and read with language fallback`() {
        genres.replaceGenres(
            Language.EN,
            listOf(
                GenreRow(28, "Action", MediaType.MOVIE),
                GenreRow(878, "Science Fiction", MediaType.MOVIE),
            ),
        )
        val saved = saveTitle(genreIds = listOf(28, 878, 28))

        val english = repository.genres(saved.id, Language.EN)
        assertEquals(listOf(28 to "Action", 878 to "Science Fiction"), english.map { it.genreId to it.name })
        assertEquals(
            listOf(28 to "Action", 878 to "Science Fiction"),
            repository.genres(saved.id, Language.RU).map { it.genreId to it.name },
        )

        // Re-saving with a shorter list replaces links and does not duplicate them.
        saveTitle(genreIds = listOf(28))
        assertEquals(listOf(28 to "Action"), repository.genres(saved.id, Language.EN).map { it.genreId to it.name })

        // Null leaves links unchanged; an empty list clears them.
        saveTitle(genreIds = null)
        assertEquals(1, repository.genres(saved.id, Language.EN).size)
        saveTitle(genreIds = emptyList())
        assertTrue(repository.genres(saved.id, Language.EN).isEmpty())
    }

    @Test
    fun `a genre id unknown to the catalog is still linked without a name`() {
        val saved = saveTitle(genreIds = listOf(999))

        val stored = repository.genres(saved.id, Language.EN)
        assertEquals(listOf(999), stored.map { it.genreId })
        assertNull(stored.single().name)
    }

    @Test
    fun `relations are saved and replaced without duplicates`() {
        val saved = saveTitle()
        val relations = TmdbTitleRelations(
            cast = listOf(
                TmdbCastRecord(101, "Timothée Chalamet", "/tim.jpg", "Paul"),
                TmdbCastRecord(102, "Zendaya", "/zen.jpg", "Chani"),
            ),
            crew = listOf(
                TmdbCrewRecord(103, "Denis Villeneuve", "Director", "Directing"),
                TmdbCrewRecord(101, "Timothée Chalamet", "Crew", "Crew"),
            ),
            countries = listOf(
                TmdbCountryRecord("US", "United States"),
                TmdbCountryRecord("CA", "Canada"),
            ),
            companies = listOf(
                TmdbCompanyRecord(10, "Legendary", "/logo.png", "US"),
            ),
            spokenLanguages = listOf(
                TmdbSpokenLanguageRecord("en", "English"),
                TmdbSpokenLanguageRecord("fr", "French"),
            ),
        )

        repository.saveRelations(saved.id, relations)
        repository.saveRelations(saved.id, relations)
        assertEquals(relations, repository.relations(saved.id))

        val replacement = relations.copy(
            cast = listOf(TmdbCastRecord(102, "Zendaya", "/zen.jpg", "Chani")),
            countries = emptyList(),
        )
        repository.saveRelations(saved.id, replacement)
        assertEquals(replacement, repository.relations(saved.id))

        // A person shared by cast and crew is stored once, and removing a relation
        // does not delete the shared person row.
        val people = dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT COUNT(*) FROM tmdb_person").use { rows ->
                    rows.next()
                    rows.getInt(1)
                }
            }
        }
        assertEquals(3, people)
    }

    @Test
    fun `seasons are upserted, translated per language and removed when absent`() {
        val saved = saveTitle()
        repository.saveSeasons(
            saved.id,
            listOf(
                TmdbSeasonSaveRequest(
                    seasonNumber = 1,
                    tmdbSeasonId = 100,
                    episodeCount = 2,
                    airDate = "2022-02-18",
                    language = Language.EN,
                    name = "Season 1",
                ),
                TmdbSeasonSaveRequest(
                    seasonNumber = 2,
                    episodeCount = 3,
                    language = Language.EN,
                    name = "Season 2",
                ),
            ),
        )

        val english = repository.seasons(saved.id, Language.EN)
        assertEquals(listOf(1, 2), english.map { it.seasonNumber })
        assertEquals("Season 1", english.first().name)
        assertEquals("Season 1", repository.seasons(saved.id, Language.RU).first().name)

        repository.saveSeasons(
            saved.id,
            listOf(
                TmdbSeasonSaveRequest(seasonNumber = 1, language = Language.RU, name = "Сезон 1"),
                TmdbSeasonSaveRequest(seasonNumber = 2, language = Language.EN, name = "Season 2"),
            ),
        )
        assertEquals("Сезон 1", repository.seasons(saved.id, Language.RU).first().name)
        assertEquals("Season 1", repository.seasons(saved.id, Language.EN).first().name)

        repository.saveSeasons(saved.id, listOf(TmdbSeasonSaveRequest(2, language = Language.EN, name = "Season 2")))
        assertEquals(listOf(2), repository.seasons(saved.id, Language.EN).map { it.seasonNumber })
    }

    @Test
    fun `episodes keep translations per language and removed episodes disappear`() {
        val saved = saveTitle()
        repository.saveEpisodes(
            saved.id,
            seasonNumber = 1,
            episodes = listOf(
                TmdbEpisodeSaveRequest(
                    episodeNumber = 1,
                    tmdbEpisodeId = 11,
                    airDate = "2022-02-18",
                    runtimeMinutes = 57,
                    stillPath = "/e1.jpg",
                    language = Language.EN,
                    name = "Good News",
                    overview = "overview",
                ),
                TmdbEpisodeSaveRequest(episodeNumber = 2, language = Language.EN, name = "Half Loop"),
            ),
        )

        val english = repository.episodes(saved.id, 1, Language.EN)
        assertEquals(listOf(1, 2), english.map { it.episodeNumber })
        assertEquals("Good News", english.first().name)
        assertEquals(57, english.first().runtimeMinutes)
        assertEquals("Good News", repository.episodes(saved.id, 1, Language.RU).first().name)

        repository.saveEpisodes(
            saved.id,
            seasonNumber = 1,
            episodes = listOf(
                TmdbEpisodeSaveRequest(episodeNumber = 1, language = Language.RU, name = "Доброе утро"),
                TmdbEpisodeSaveRequest(episodeNumber = 2, language = Language.RU, name = "Половина времени"),
            ),
        )
        assertEquals("Доброе утро", repository.episodes(saved.id, 1, Language.RU).first().name)
        assertEquals("Good News", repository.episodes(saved.id, 1, Language.EN).first().name)

        repository.saveEpisodes(
            saved.id,
            seasonNumber = 1,
            episodes = listOf(TmdbEpisodeSaveRequest(episodeNumber = 1, language = Language.RU, name = "Доброе утро")),
        )
        val remaining = repository.episodes(saved.id, 1, Language.RU)
        assertEquals(listOf(1), remaining.map { it.episodeNumber })
        assertEquals(11, remaining.single().tmdbEpisodeId)
        assertTrue(repository.episodes(saved.id, 99, Language.RU).isEmpty())
    }

    @Test
    fun `saveGraph rolls back the whole graph when a later write fails`() {
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.execute(
                    "CREATE TRIGGER fail_season BEFORE INSERT ON tmdb_season " +
                        "BEGIN SELECT RAISE(ABORT, 'season write failed'); END",
                )
            }
        }
        val tmdbId = 777001L

        assertFailsWith<Exception> {
            repository.saveGraph(
                request = TmdbTitleSaveRequest(
                    mediaType = MediaType.MOVIE,
                    tmdbId = tmdbId,
                    translation = TmdbTitleTranslation(Language.RU, "Сломанный граф"),
                ),
                relations = TmdbTitleRelations(),
                seasons = listOf(TmdbSeasonSaveRequest(seasonNumber = 1, language = Language.RU, name = "Сезон 1")),
                genres = listOf(GenreRow(28, "Боевик", MediaType.MOVIE)),
                now = 1_000,
            )
        }

        assertNull(repository.findTitle(MediaType.MOVIE, tmdbId))
    }
}
