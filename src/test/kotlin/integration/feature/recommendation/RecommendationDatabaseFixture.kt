package com.github.korurg.integration.feature.recommendation

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.AudioStudioRepository
import com.github.korurg.database.SeasonAudioPreferenceRepository
import com.github.korurg.database.TitleAudioPreferenceRepository
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.audio.AudioStudioSettingsService
import com.github.korurg.shared.serialization.AppJson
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

/** Temporary SQLite + config for recommendation service tests. */
open class RecommendationDatabaseFixture {

    protected val directory = Files.createTempDirectory("kmovie-recommendation")
    private val databasePath = directory.resolve("kmovie.db")

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
        },
    )

    protected val audioService: AudioService
    protected val audioSettingsService: AudioStudioSettingsService
    protected val configurationService: ConfigurationService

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
        val studios = AudioStudioRepository(client)
        audioService = AudioService(
            studios,
            TitleAudioPreferenceRepository(client),
            SeasonAudioPreferenceRepository(client),
        )
        audioSettingsService = AudioStudioSettingsService(studios)
        configurationService = ConfigurationService(
            AppJson.file,
            directory.resolve("config.json"),
        )
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }
}
