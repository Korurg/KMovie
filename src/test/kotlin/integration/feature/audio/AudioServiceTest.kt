package com.github.korurg.integration.feature.audio

import com.github.korurg.database.AudioStudioRepository
import com.github.korurg.database.SeasonAudioPreferenceRepository
import com.github.korurg.database.TitleAudioPreferenceRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.audio.AudioStudioSettingsService
import com.github.korurg.feature.audio.AudioStudioSettingsService.Outcome
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.release.MediaTrack
import com.github.korurg.shared.release.SearchResult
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
import java.sql.DriverManager
import kotlin.io.path.absolutePathString
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Studios learned from search results: browsing writes nothing, picking a name
 * creates it, and the second spelling of the same studio finds the same row.
 */
class AudioServiceTest {

    private val directory = Files.createTempDirectory("kmovie-audio-service")
    private val databasePath = directory.resolve("kmovie.db")

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
        },
    )

    private val studios: AudioStudioRepository
    private val titles: TitleRepository
    private val service: AudioService
    private val settings: AudioStudioSettingsService

    init {
        dataSource.connection.use { connection ->
            val database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(JdbcConnection(connection))
            Liquibase("db/changelog/db.changelog-master.yaml", ClassLoaderResourceAccessor(), database)
                .use { it.update(Contexts(), LabelExpression()) }
        }
        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate("DELETE FROM studio_alias")
                statement.executeUpdate("DELETE FROM audio_studio")
            }
        }
        val client = newKSqlClient {
            setDialect(SQLiteDialect())
            setConnectionManager(ConnectionManager.simpleConnectionManager(dataSource))
        }
        studios = AudioStudioRepository(client)
        titles = TitleRepository(client)
        service = AudioService(
            studios,
            TitleAudioPreferenceRepository(client),
            SeasonAudioPreferenceRepository(client),
        )
        settings = AudioStudioSettingsService(studios)
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    private fun result(
        voices: List<String>,
        trackTitles: List<String> = emptyList(),
        tracks: List<MediaTrack>? = null,
    ): SearchResult = SearchResult(
        title = "Sintel",
        size = 1_000_000,
        quality = VideoQuality.P1080,
        categories = listOf("5000"),
        audio = voices,
        seasons = emptyList(),
        seeders = 10,
        peers = 1,
        episodeCount = 0,
        avgEpisodeSeconds = null,
        totalSeconds = 5_000,
        audioTracks = tracks ?: trackTitles.map { MediaTrack(kind = "audio", title = it) },
    )

    @Test
    fun `browsing a result creates no studios`() {
        val options = service.optionsFor(result(listOf("LostFilm", "Yakuza")))

        assertEquals(2, options.size)
        assertEquals(true, options.all { it.studioId == null })
        assertEquals(emptyList(), settings.studios())
    }

    @Test
    fun `two spellings of one studio collapse into one option`() {
        service.ensureStudio("LostFilm")

        val options = service.optionsFor(result(listOf("LostFilmHD"), listOf("LostFilm Demo", "Yakuza Demo")))

        val lostfilm = options.filter { it.displayName == "LostFilm" }
        assertEquals(1, lostfilm.size, "got $options")
        assertEquals(0, lostfilm.single().audioTrackIndex)
        assertNotNull(lostfilm.single().studioId)
    }

    @Test
    fun `a new spelling joins the studio it fuzzy-matches`() {
        val dubbed = service.ensureStudio("LostFilm")

        val found = service.ensureStudio("LostFilm Demo")

        assertEquals(dubbed?.id, found?.id)
        assertEquals(2, studios.allAliases().size, "the second spelling must become an alias")
    }

    @Test
    fun `a new spelling containing an alias becomes its alias`() {
        val lostfilm = assertNotNull(service.ensureStudio("LostFilm"))

        val mvo = assertNotNull(service.ensureStudio("LostFilm MVO"))

        assertEquals(lostfilm.id, mvo.id)
        assertTrue(studios.allAliases().any { it.normalizedKey == "lostfilm mvo" })
        assertEquals(2, studios.allAliases().size)
    }

    @Test
    fun `a shorter name does not join a longer studio`() {
        val mvo = assertNotNull(service.ensureStudio("LostFilm MVO"))

        val short = assertNotNull(service.ensureStudio("LostFilm"))

        assertNotEquals(mvo.id, short.id)
        assertEquals(2, settings.studios().size)
    }

    @Test
    fun `manual studio edits validate names and aliases`() {
        val created = assertIs<Outcome.Updated>(settings.createStudio("Yakuza"))
        val yakuzaId = created.studio.id
        assertEquals(listOf("yakuza"), created.studio.aliases.map { it.normalizedKey })

        assertEquals(Outcome.NameTaken, settings.createStudio("  YAKUZA! "))
        assertEquals(Outcome.InvalidName, settings.createStudio("Russian"))
        assertEquals(Outcome.InvalidName, settings.addAlias(yakuzaId, "Audio"))

        val other = assertIs<Outcome.Updated>(settings.createStudio("LostFilm"))
        val lostfilmId = other.studio.id

        val withAlias = assertIs<Outcome.Updated>(settings.addAlias(yakuzaId, "Yakuza HD"))
        assertTrue(withAlias.studio.aliases.any { it.normalizedKey == "yakuza hd" })
        assertEquals(Outcome.NameTaken, settings.addAlias(lostfilmId, "Yakuza HD"))
        assertEquals(Outcome.NameTaken, settings.addAlias(yakuzaId, "Yakuza HD"))

        assertEquals(Outcome.ProtectedAlias, settings.removeAlias(yakuzaId, "yakuza"))
        val withoutAlias = assertIs<Outcome.Updated>(settings.removeAlias(yakuzaId, "yakuza hd"))
        assertTrue(withoutAlias.studio.aliases.none { it.normalizedKey == "yakuza hd" })
        assertEquals(Outcome.AliasNotFound, settings.removeAlias(yakuzaId, "yakuza hd"))

        assertEquals(Outcome.NameTaken, settings.renameStudio(lostfilmId, "Yakuza"))
        val renamed = assertIs<Outcome.Updated>(settings.renameStudio(yakuzaId, "Yakuza Reloaded"))
        assertEquals("Yakuza Reloaded", renamed.studio.name)
        assertEquals(
            setOf("yakuza", "yakuza reloaded"),
            renamed.studio.aliases.map { it.normalizedKey }.toSet(),
        )

        assertEquals(Outcome.Deleted(yakuzaId), settings.deleteStudio(yakuzaId))
        assertEquals(Outcome.StudioNotFound, settings.deleteStudio(yakuzaId))
        assertEquals(1, settings.studioSettings().size)
    }

    @Test
    fun `probe tracks are offered without tracker voices`() {
        val lostfilm = assertNotNull(service.ensureStudio("LostFilm"))

        val options = service.optionsFor(result(listOf("Yakuza", "TVShows"), listOf("LostFilm", "Yakuza")))

        assertEquals(listOf(0, 1), options.map { it.audioTrackIndex })
        assertEquals(setOf("LostFilm", "Yakuza"), options.map { it.displayName }.toSet())
        assertEquals(lostfilm.id, options.first { it.displayName == "LostFilm" }.studioId)
    }

    @Test
    fun `a single generic track takes the tracker voice`() {
        val lostfilm = assertNotNull(service.ensureStudio("LostFilm"))

        val options = service.optionsFor(
            result(listOf("LostFilm"), tracks = listOf(MediaTrack(kind = "audio", language = "Russian"))),
        )

        assertEquals(1, options.size)
        assertEquals("LostFilm", options.single().displayName)
        assertEquals(lostfilm.id, options.single().studioId)
        assertEquals(0, options.single().audioTrackIndex)
    }

    @Test
    fun `a single generic track takes the best-rated tracker voice`() {
        val lostfilm = assertNotNull(service.ensureStudio("LostFilm"))
        val yakuza = assertNotNull(service.ensureStudio("Yakuza"))
        settings.setRating(lostfilm.id, 5)
        settings.setRating(yakuza.id, 1)

        val options = service.optionsFor(
            result(
                voices = listOf("Yakuza", "LostFilm"),
                tracks = listOf(MediaTrack(kind = "audio", title = "Track 1")),
            ),
        )

        assertEquals(1, options.size)
        assertEquals("LostFilm", options.single().displayName)
        assertEquals(5, options.single().rating)
        assertEquals(0, options.single().audioTrackIndex)
    }

    @Test
    fun `a single matched track ignores the tracker voices`() {
        val lostfilm = assertNotNull(service.ensureStudio("LostFilm"))
        assertNotNull(service.ensureStudio("Yakuza"))

        val options = service.optionsFor(
            result(
                voices = listOf("Yakuza"),
                tracks = listOf(MediaTrack(kind = "audio", title = "LostFilm")),
            ),
        )

        assertEquals(1, options.size)
        assertEquals(lostfilm.id, options.single().studioId)
        assertEquals(0, options.single().audioTrackIndex)
    }

    @Test
    fun `a generic track with no tracker voices stays unmatched`() {
        val options = service.optionsFor(
            result(voices = emptyList(), tracks = listOf(MediaTrack(kind = "audio", title = "Track 1"))),
        )

        assertEquals(1, options.size)
        assertEquals("Track 1", options.single().displayName)
        assertNull(options.single().studioId)
        assertEquals(0, options.single().audioTrackIndex)
    }

    @Test
    fun `empty probe falls back to tracker voices`() {
        val options = service.optionsFor(result(voices = listOf("LostFilm", "Yakuza"), tracks = emptyList()))

        assertEquals(listOf("LostFilm", "Yakuza"), options.map { it.displayName })
        assertTrue(options.all { it.audioTrackIndex == null })
    }

    @Test
    fun `an unknown name resolves to nothing until it is picked`() {
        assertNull(service.resolve("Yakuza"))

        val created = service.ensureStudio("Yakuza")
        assertNotNull(created)
        assertEquals(created.id, service.resolve("Yakuza")?.id)
    }

    @Test
    fun `a generic stream title remembers nothing`() {
        assertNull(service.rememberStreamTitle("Русский"))
        assertNull(service.findStudioForTitle("Audio"))
        assertEquals(emptyList(), settings.studios())
    }

    @Test
    fun `a title inherits the studio chosen for it`() {
        val title = titles.saveReleaseTitle(MediaType.MOVIE, "Sintel", 2010)
        val studio = assertNotNull(service.ensureStudio("LostFilm"))

        service.rememberTitleChoice(title.id, studio.id)

        assertEquals(studio.id, service.preferredForTitle(title.id)?.id)
    }

    @Test
    fun `a stream name maps to one picker option`() {
        val lostfilm = assertNotNull(service.ensureStudio("LostFilm"))

        val option = assertNotNull(service.optionForName("LostFilm", 1))

        assertEquals(lostfilm.id, option.studioId)
        assertEquals("LostFilm", option.displayName)
        assertEquals(lostfilm.rating, option.rating)
        assertEquals(1, option.audioTrackIndex)
        assertNull(service.optionForName(null, 1))
        assertNull(service.optionForName("  ", 1))
    }

    @Test
    fun `a season keeps its own preferred studio`() {
        val title = titles.saveReleaseTitle(MediaType.TV, "Sintel Series", 2020)
        val lostfilm = assertNotNull(service.ensureStudio("LostFilm"))
        val yakuza = assertNotNull(service.ensureStudio("Yakuza"))

        assertNull(service.preferredForSeason(title.id, 1))

        service.rememberSeasonChoice(title.id, 1, lostfilm.id)
        service.rememberSeasonChoice(title.id, 2, yakuza.id)
        assertEquals(lostfilm.id, service.preferredForSeason(title.id, 1)?.id)
        assertEquals(yakuza.id, service.preferredForSeason(title.id, 2)?.id)

        service.rememberSeasonChoice(title.id, 1, yakuza.id)
        assertEquals(yakuza.id, service.preferredForSeason(title.id, 1)?.id)
    }

    @Test
    fun `rating travels with the studio and orders the list`() {
        val lostfilm = assertNotNull(service.ensureStudio("LostFilm"))
        val yakuza = assertNotNull(service.ensureStudio("Yakuza"))

        settings.setRating(lostfilm.id, 1)
        settings.setRating(yakuza.id, 5)

        val ordered = settings.studios()
        assertEquals(yakuza.id, ordered.first().id)
        assertEquals(lostfilm.id, ordered.last().id)
    }
}
