package com.github.korurg.unit.feature.audio

import com.github.korurg.database.AudioStudioRepository
import com.github.korurg.feature.audio.AudioStudioSettingsService
import com.github.korurg.feature.audio.AudioStudioSettingsService.Outcome
import com.github.korurg.feature.audio.domain.AudioSettingsSort
import com.github.korurg.feature.audio.ui.AudioSettingsStateHolder
import com.github.korurg.shared.i18n.MessageKey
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** State holder of the audio settings page against a real SQLite database. */
class AudioSettingsStateHolderTest {

    private val directory = Files.createTempDirectory("kmovie-audio-settings")
    private val databasePath = directory.resolve("kmovie.db")

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
        },
    )

    private val settings: AudioStudioSettingsService
    private val holder: AudioSettingsStateHolder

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
        settings = AudioStudioSettingsService(AudioStudioRepository(client))
        holder = AudioSettingsStateHolder(settings)
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    private fun created(name: String): Outcome.Updated = assertIs(settings.createStudio(name))

    @Test
    fun `entering loads studios with sorting and filtering`() {
        val beta = created("Beta").studio
        val gamma = created("Gamma").studio
        val alpha = created("Alpha").studio
        settings.setRating(beta.id, 5)
        settings.setRating(gamma.id, 5)
        settings.setRating(alpha.id, 2)
        assertIs<Outcome.Updated>(settings.addAlias(beta.id, "Бета HD"))

        holder.onScreenEntered()
        assertEquals(listOf("Beta", "Gamma", "Alpha"), holder.state.value.studios.map { it.name })

        val betaItem = holder.state.value.studios.first { it.name == "Beta" }
        assertEquals(false, betaItem.aliases.first { it.alias == "Beta" }.removable)
        assertEquals(true, betaItem.aliases.first { it.alias == "Бета HD" }.removable)

        holder.onSortChanged(AudioSettingsSort.NAME)
        assertEquals(listOf("Alpha", "Beta", "Gamma"), holder.state.value.studios.map { it.name })

        holder.onQueryChanged("бета")
        assertEquals(listOf("Beta"), holder.state.value.studios.map { it.name })

        holder.onQueryChanged("GAM")
        assertEquals(listOf("Gamma"), holder.state.value.studios.map { it.name })

        holder.onQueryChanged(" ")
        assertEquals(listOf("Alpha", "Beta", "Gamma"), holder.state.value.studios.map { it.name })
    }

    @Test
    fun `rating change reorders and unknown studio reports an error`() {
        val beta = created("Beta").studio
        val gamma = created("Gamma").studio
        val alpha = created("Alpha").studio
        settings.setRating(beta.id, 5)
        settings.setRating(gamma.id, 5)
        settings.setRating(alpha.id, 2)
        holder.onScreenEntered()

        holder.onRatingChanged(alpha.id, 5)
        assertEquals(listOf("Alpha", "Beta", "Gamma"), holder.state.value.studios.map { it.name })
        assertNull(holder.state.value.messageKey)
        assertEquals(5, settings.studioSettings().first { it.id == alpha.id }.rating)

        holder.onRatingChanged(9999, 1)
        assertEquals(MessageKey.AUDIO_SETTINGS_NOT_FOUND, holder.state.value.messageKey)
        assertEquals(listOf("Alpha", "Beta", "Gamma"), holder.state.value.studios.map { it.name })
    }

    @Test
    fun `studio and alias edits refresh the list`() {
        holder.onScreenEntered()

        holder.onStudioAdded("Yakuza")
        val added = holder.state.value.studios.single()
        assertEquals("Yakuza", added.name)
        assertEquals(listOf("yakuza"), added.aliases.map { it.normalizedKey })
        assertNull(holder.state.value.messageKey)

        holder.onAliasAdded(added.id, "Yakuza HD")
        assertEquals(
            setOf("yakuza", "yakuza hd"),
            holder.state.value.studios.single().aliases.map { it.normalizedKey }.toSet(),
        )

        holder.onStudioRenamed(added.id, "Yakuza Reloaded")
        val renamed = holder.state.value.studios.single()
        assertEquals("Yakuza Reloaded", renamed.name)
        assertEquals(
            setOf("yakuza", "yakuza hd", "yakuza reloaded"),
            renamed.aliases.map { it.normalizedKey }.toSet(),
        )
        assertEquals(false, renamed.aliases.first { it.normalizedKey == "yakuza reloaded" }.removable)
        assertEquals(true, renamed.aliases.first { it.normalizedKey == "yakuza" }.removable)

        holder.onAliasRemoved(added.id, "yakuza hd")
        assertEquals(
            setOf("yakuza", "yakuza reloaded"),
            holder.state.value.studios.single().aliases.map { it.normalizedKey }.toSet(),
        )

        holder.onStudioDeleted(added.id)
        assertTrue(holder.state.value.studios.isEmpty())
        assertNull(holder.state.value.messageKey)
    }

    @Test
    fun `edit errors map to message keys and clear after success`() {
        holder.onStudioAdded("Yakuza")
        val id = holder.state.value.studios.single().id

        holder.onStudioAdded("yakuza")
        assertEquals(MessageKey.AUDIO_SETTINGS_NAME_TAKEN, holder.state.value.messageKey)
        assertEquals(1, holder.state.value.studios.size)

        holder.onStudioAdded("")
        assertEquals(MessageKey.AUDIO_SETTINGS_INVALID_NAME, holder.state.value.messageKey)
        assertNull(holder.state.value.messageStudioId)

        holder.onAliasAdded(id, "Audio")
        assertEquals(MessageKey.AUDIO_SETTINGS_INVALID_NAME, holder.state.value.messageKey)
        assertEquals(id, holder.state.value.messageStudioId)

        holder.onAliasRemoved(id, "yakuza")
        assertEquals(MessageKey.AUDIO_SETTINGS_PROTECTED_ALIAS, holder.state.value.messageKey)

        holder.onAliasRemoved(id, "missing")
        assertEquals(MessageKey.AUDIO_SETTINGS_NOT_FOUND, holder.state.value.messageKey)

        holder.onStudioDeleted(9999)
        assertEquals(MessageKey.AUDIO_SETTINGS_NOT_FOUND, holder.state.value.messageKey)

        holder.onAliasAdded(id, "Yakuza HD")
        assertNull(holder.state.value.messageKey)
        assertEquals(2, holder.state.value.studios.single().aliases.size)
    }
}
