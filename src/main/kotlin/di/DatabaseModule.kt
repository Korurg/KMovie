package com.github.korurg.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.PlaybackHistoryRepository
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.github.oshai.kotlinlogging.KotlinLogging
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
import org.koin.dsl.module
import org.koin.dsl.onClose
import java.nio.file.Files
import java.nio.file.Path

private val databaseLogger = KotlinLogging.logger {}

fun databaseModule(
    databasePath: (ConfigurationService) -> Path = { configuration ->
        configuration.paths.rootPath()
            .resolve(ConfigurationService.DATABASE_FILE_NAME)
    },
    changelog: String = "db/changelog/db.changelog-master.yaml",
) = module {
    single(createdAtStart = true) {
        // The database lives under the configured data root, next to the caches.
        val resolvedPath = databasePath(get())
        resolvedPath.toAbsolutePath().parent?.let(Files::createDirectories)
        val dataSource = HikariDataSource(
            HikariConfig().apply {
                jdbcUrl = "jdbc:sqlite:${resolvedPath.toAbsolutePath()}"
                maximumPoolSize = 1
                connectionInitSql = "PRAGMA foreign_keys = ON"
                addDataSourceProperty("busy_timeout", "5000")
            },
        )
        runCatching {
            dataSource.connection.use { connection ->
                val database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(JdbcConnection(connection))
                Liquibase(changelog, ClassLoaderResourceAccessor(), database).use { liquibase ->
                    liquibase.update(Contexts(), LabelExpression())
                }
            }
            dataSource
        }.onFailure { error ->
            databaseLogger.error(error) { "database: migration failed for ${resolvedPath.toAbsolutePath()}" }
            dataSource.close()
        }.getOrThrow()
    } onClose { it?.close() }

    single<KSqlClient> {
        val dataSource = get<HikariDataSource>()
        newKSqlClient {
            setDialect(SQLiteDialect())
            setConnectionManager(ConnectionManager.simpleConnectionManager(dataSource))
        }
    }
    single { PlaybackHistoryRepository(get()) }
}
