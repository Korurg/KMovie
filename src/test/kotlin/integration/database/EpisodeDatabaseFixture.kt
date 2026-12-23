package com.github.korurg.integration.database

import com.github.korurg.database.CollectionRepository
import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.PlaybackHistoryRepository
import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TitleLinksRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.TitleStatusRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.TitleSaveRequest
import com.github.korurg.database.domain.application.TitleTranslation
import com.github.korurg.feature.episodes.EpisodeFileService
import com.github.korurg.feature.episodes.SeriesBlockService
import com.github.korurg.feature.episodes.TorrentEpisodeService
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.torrent.TorrentFile
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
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
import java.nio.file.Files
import kotlin.io.path.absolutePathString
import kotlin.test.AfterTest

/**
 * Fixture shared by the episode repository and the series block tests: the real
 * changelog against a temporary SQLite file, the three repositories and the service
 * wired as in the app.
 */
open class EpisodeDatabaseFixture {

    protected val directory = Files.createTempDirectory("kmovie-episodes")
    private val databasePath = directory.resolve("kmovie.db")
    protected val hash = "08ada5a7a6183aae1e09d831df6748d566095a10"

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
            connectionInitSql = "PRAGMA foreign_keys = ON"
        },
    )

    protected val sql: KSqlClient
    protected val titles: TitleRepository
    protected val tmdbTitles: TmdbTitleRepository
    protected val episodes: EpisodeRepository
    protected val progress: WatchProgressRepository
    protected val collection: CollectionRepository
    protected val links: TitleLinksRepository
    protected val releases: ReleaseTorrentRepository
    protected val statuses: TitleStatusRepository
    protected val playbackHistory: PlaybackHistoryRepository
    protected val service: TorrentEpisodeService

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
        titles = TitleRepository(sql)
        tmdbTitles = TmdbTitleRepository(sql)
        episodes = EpisodeRepository(sql)
        progress = WatchProgressRepository(sql)
        collection = CollectionRepository(sql)
        links = TitleLinksRepository(sql)
        releases = ReleaseTorrentRepository(sql)
        statuses = TitleStatusRepository(sql)
        playbackHistory = PlaybackHistoryRepository(sql)
        service = TorrentEpisodeService(EpisodeFileService(episodes, progress), SeriesBlockService(episodes, progress))
    }

    protected fun closeDatabase() {
        dataSource.close()
    }

    protected fun execute(sql: String) {
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement -> statement.executeUpdate(sql) }
        }
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    protected fun createSeries(): Long = titles.saveTitle(
        TitleSaveRequest(
            mediaType = MediaType.TV,
            tmdbId = 95396,
            translation = TitleTranslation(Language.RU, "Разделение", "Severance", null),
            posterPath = null,
            backdropPath = null,
            releaseYear = 2022,
            voteAverage = 8.7,
        ),
    ).id

    protected fun torrent(vararg paths: String): List<TorrentFile> =
        paths.mapIndexed { index, path -> TorrentFile(id = index + 1, path = path, length = 1_000L * (index + 1)) }

    /** A torrent whose files have explicit sizes, for tests about which file is picked. */
    protected fun torrent(vararg files: Pair<String, Long>): List<TorrentFile> =
        files.mapIndexed { index, (path, length) -> TorrentFile(id = index + 1, path = path, length = length) }
}
