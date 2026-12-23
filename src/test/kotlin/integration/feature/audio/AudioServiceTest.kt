package com.github.korurg.integration.feature.audio

import com.github.korurg.database.AudioStudioRepository
import com.github.korurg.database.TitleAudioPreferenceRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.feature.audio.AudioService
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull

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
        service = AudioService(studios, TitleAudioPreferenceRepository(client))
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    private fun result(voices: List<String>, trackTitles: List<String> = emptyList()): SearchResult = SearchResult(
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
        audioTracks = trackTitles.map { MediaTrack(kind = "audio", title = it) },
    )

    @Test
    fun `browsing a result creates no studios`() {
        val options = service.optionsFor(result(listOf("LostFilm", "Yakuza")))

        assertEquals(2, options.size)
        assertEquals(true, options.all { it.studioId == null })
        assertEquals(emptyList(), service.studios())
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
        assertEquals(emptyList(), service.studios())
    }

    @Test
    fun `a title inherits the studio chosen for it`() {
        val title = titles.saveReleaseTitle(MediaType.MOVIE, "Sintel", 2010)
        val studio = assertNotNull(service.ensureStudio("LostFilm"))

        service.rememberTitleChoice(title.id, studio.id)

        assertEquals(studio.id, service.preferredForTitle(title.id)?.id)
    }

    @Test
    fun `rating travels with the studio and orders the list`() {
        val lostfilm = assertNotNull(service.ensureStudio("LostFilm"))
        val yakuza = assertNotNull(service.ensureStudio("Yakuza"))

        service.setRating(lostfilm.id, 1)
        service.setRating(yakuza.id, 5)

        val ordered = service.studios()
        assertEquals(yakuza.id, ordered.first().id)
        assertEquals(lostfilm.id, ordered.last().id)
    }
}
