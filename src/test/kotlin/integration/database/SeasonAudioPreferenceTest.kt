package com.github.korurg.integration.database

import com.github.korurg.database.AudioStudioRepository
import com.github.korurg.database.SeasonAudioPreferenceRepository
import com.github.korurg.database.TitleRepository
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
import kotlin.test.assertNull

/** Season preferences against the real SQLite changelog. */
class SeasonAudioPreferenceTest {

    private val directory = Files.createTempDirectory("kmovie-season-audio")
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
    private val seasons: SeasonAudioPreferenceRepository
    private val titles: TitleRepository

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
        studios = AudioStudioRepository(client)
        seasons = SeasonAudioPreferenceRepository(client)
        titles = TitleRepository(client)
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `a season keeps one preferred studio that a new pick replaces`() {
        val title = titles.saveReleaseTitle(MediaType.TV, "Season Show", 2024)
        val first = studios.createStudio("Season Studio One", "season studio one")
        val second = studios.createStudio("Season Studio Two", "season studio two")

        assertNull(seasons.find(title.id, 1))

        val saved = seasons.remember(title.id, 1, first.id)
        assertEquals(title.id, saved.titleId)
        assertEquals(1, saved.seasonNumber)
        assertEquals(first.id, saved.studioId)
        assertEquals(first.id, seasons.find(title.id, 1)?.studioId)

        val replaced = seasons.remember(title.id, 1, second.id)
        assertEquals(saved.id, replaced.id)
        assertEquals(second.id, seasons.find(title.id, 1)?.studioId)

        seasons.remember(title.id, 2, first.id)
        assertEquals(second.id, seasons.find(title.id, 1)?.studioId)
        assertEquals(first.id, seasons.find(title.id, 2)?.studioId)
    }

    @Test
    fun `deleting a title removes its season preferences`() {
        val title = titles.saveReleaseTitle(MediaType.TV, "Deleted Show", 2024)
        val studio = studios.createStudio("Season Studio", "season studio")
        seasons.remember(title.id, 1, studio.id)

        dataSource.connection.use { connection ->
            connection.prepareStatement("DELETE FROM title WHERE id = ?").use { statement ->
                statement.setLong(1, title.id)
                statement.executeUpdate()
            }
        }

        assertNull(seasons.find(title.id, 1))
    }
}
