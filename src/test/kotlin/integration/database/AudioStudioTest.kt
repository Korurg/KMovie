package com.github.korurg.integration.database

import com.github.korurg.database.AudioStudioRepository
import com.github.korurg.database.TitleAudioPreferenceRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.WatchPositionUpdate
import com.github.korurg.database.domain.application.WatchStartRequest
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
import java.sql.DriverManager
import kotlin.io.path.absolutePathString
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Dubbing studios against the real changelog: one studio many aliases, one
 * preference per title, and the per-file choice surviving a position save.
 */
class AudioStudioTest {

    private val directory = Files.createTempDirectory("kmovie-audio")
    private val databasePath = directory.resolve("kmovie.db")

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
            connectionInitSql = "PRAGMA foreign_keys = ON"
        },
    )

    private val studios: AudioStudioRepository
    private val preferences: TitleAudioPreferenceRepository
    private val progress: WatchProgressRepository
    private val titles: TitleRepository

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
        preferences = TitleAudioPreferenceRepository(client)
        progress = WatchProgressRepository(client)
        titles = TitleRepository(client)
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `an alias finds the studio it was learned from`() {
        val studio = studios.createStudio("LostFilm", "lostfilm")

        studios.addAlias(studio.id, "LostFilmHD", "lostfilmhd")

        assertEquals(studio.id, studios.findByNormalizedKey("lostfilmhd")?.id)
        assertEquals(studio.id, studios.findByNormalizedKey("lostfilm")?.id)
    }

    @Test
    fun `an unknown alias finds no studio yet`() {
        studios.createStudio("LostFilm", "lostfilm")

        assertNull(studios.findByNormalizedKey("yakuza"))
    }

    @Test
    fun `rating is global and clamped`() {
        val studio = studios.createStudio("LostFilm", "lostfilm")

        studios.setRating(studio.id, 5)
        assertEquals(5, studios.findById(studio.id)?.rating)

        studios.setRating(studio.id, 99)
        assertEquals(5, studios.findById(studio.id)?.rating)
    }

    @Test
    fun `a title keeps one preferred studio`() {
        val title = titles.saveReleaseTitle(MediaType.MOVIE, "Sintel", 2010)
        val lostfilm = studios.createStudio("LostFilm", "lostfilm")
        val yakuza = studios.createStudio("Yakuza", "yakuza")

        assertNull(preferences.find(title.id))

        preferences.remember(title.id, lostfilm.id)
        assertEquals(lostfilm.id, preferences.find(title.id)?.studioId)

        preferences.remember(title.id, yakuza.id)
        assertEquals(yakuza.id, preferences.find(title.id)?.studioId)
    }

    @Test
    fun `studios are listed with aliases and edits persist`() {
        val studio = studios.createStudio("LostFilm", "lostfilm")
        studios.addAlias(studio.id, "LostFilmHD", "lostfilmhd")

        val listed = studios.allWithAliases().single()
        assertEquals(studio.id, listed.studio.id)
        assertEquals(setOf("lostfilm", "lostfilmhd"), listed.aliases.map { it.normalizedKey }.toSet())

        assertEquals("LostFilm.TV", studios.renameStudio(studio.id, "LostFilm.TV")?.canonicalName)
        studios.addAlias(studio.id, "LostFilm.TV", "lostfilm tv")
        assertEquals(
            setOf("lostfilm", "lostfilmhd", "lostfilm tv"),
            studios.allWithAliases().single().aliases.map { it.normalizedKey }.toSet(),
        )

        assertTrue(studios.deleteAlias(studio.id, "lostfilmhd"))
        assertEquals(
            setOf("lostfilm", "lostfilm tv"),
            studios.allWithAliases().single().aliases.map { it.normalizedKey }.toSet(),
        )

        assertTrue(studios.deleteStudio(studio.id))
        assertNull(studios.findById(studio.id))
        assertTrue(studios.allAliases().isEmpty())
    }

    @Test
    fun `deleting a studio drops its title preference`() {
        val title = titles.saveReleaseTitle(MediaType.MOVIE, "Sintel", 2010)
        val studio = studios.createStudio("LostFilm", "lostfilm")
        preferences.remember(title.id, studio.id)

        assertTrue(studios.deleteStudio(studio.id))

        assertNull(preferences.find(title.id))
    }

    @Test
    fun `a file remembers its studio and track without touching the playhead`() {
        val studio = studios.createStudio("LostFilm", "lostfilm")

        progress.markWatched(
            WatchStartRequest(
                torrentHash = "abc123",
                filePath = "Sintel.mkv",
                fileIndex = 6,
                audioStudioId = studio.id,
                audioTrackIndex = 2,
            ),
        )
        progress.savePosition(
            WatchPositionUpdate(
                torrentHash = "abc123",
                filePath = "Sintel.mkv",
                fileIndex = 6,
                positionSeconds = 754,
                durationSeconds = 888,
                finished = false,
            ),
        )

        val stored = assertNotNull(progress.find("abc123", "Sintel.mkv"))
        assertEquals(studio.id, stored.audioStudioId)
        assertEquals(2, stored.audioTrackIndex)
        assertEquals(754, stored.positionSeconds)

        // A later choice replaces the earlier one and still leaves the position.
        progress.saveAudioChoice("abc123", "Sintel.mkv", 6, studio.id, 1)
        val after = assertNotNull(progress.find("abc123", "Sintel.mkv"))
        assertEquals(1, after.audioTrackIndex)
        assertEquals(754, after.positionSeconds)
    }
}
