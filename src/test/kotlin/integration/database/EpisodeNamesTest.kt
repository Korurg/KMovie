package com.github.korurg.integration.database

import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.EpisodeKey
import com.github.korurg.database.domain.application.TitleSaveRequest
import com.github.korurg.database.domain.application.TitleTranslation
import com.github.korurg.database.domain.tmdb.TmdbEpisodeSaveRequest
import com.github.korurg.feature.episodes.EpisodeFileService
import com.github.korurg.feature.episodes.SeriesBlockService
import com.github.korurg.feature.episodes.TorrentEpisodeService
import com.github.korurg.feature.tmdb.domain.TmdbSeason
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.runBlocking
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Episode names: stored per language next to the episode, and shown by the series
 * block for a catalog episode no file holds yet.
 */
class EpisodeNamesTest {

    private val directory = Files.createTempDirectory("kmovie-episode-names")
    private val databasePath = directory.resolve("kmovie.db")

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
            connectionInitSql = "PRAGMA foreign_keys = ON"
        },
    )

    private val sql: KSqlClient
    private val titles: TitleRepository
    private val tmdbTitles: TmdbTitleRepository
    private val episodes: EpisodeRepository
    private val service: TorrentEpisodeService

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
        val progress = WatchProgressRepository(sql)
        service = TorrentEpisodeService(EpisodeFileService(episodes, progress), SeriesBlockService(episodes, progress))
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    private fun createSeries(): Long = titles.saveTitle(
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

    private fun tmdbTitleId(): Long = assertNotNull(tmdbTitles.findTitle(MediaType.TV, 95396)).id

    @Test
    fun `a stored name is shown for an episode no file holds`() = runBlocking {
        val titleId = createSeries()
        tmdbTitles.saveEpisodes(
            tmdbTitleId(),
            seasonNumber = 1,
            episodes = listOf(
                TmdbEpisodeSaveRequest(
                    episodeNumber = 1,
                    airDate = "2022-02-18",
                    runtimeMinutes = 57,
                    stillPath = "/e1.jpg",
                    language = Language.RU,
                    name = "Доброе утро, мисс Кобел",
                ),
                TmdbEpisodeSaveRequest(
                    episodeNumber = 2,
                    airDate = "2022-02-25",
                    runtimeMinutes = 53,
                    language = Language.RU,
                    name = "Половина времени",
                ),
            ),
        )
        episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 1), EpisodeKey(1, 2)))

        val block = service.seriesBlock(
            titleId = titleId,
            catalog = listOf(TmdbSeason(1, "Сезон 1", 2, 2022, null)),
            filesByHash = emptyMap(),
            language = Language.RU,
        )

        val season = block.seasons.single()
        assertEquals(
            listOf("Доброе утро, мисс Кобел", "Половина времени"),
            season.episodes.map { it.name },
        )
        assertEquals("2022-02-18", season.episodes.first().airDate)
        assertEquals(57, season.episodes.first().runtimeMinutes)
        assertEquals("/e1.jpg", season.episodes.first().stillPath)
    }

    @Test
    fun `a name is stored per language and does not overwrite another language`() {
        val titleId = createSeries()
        val row = episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 1))).single()
        tmdbTitles.saveEpisodes(
            tmdbTitleId(),
            seasonNumber = 1,
            episodes = listOf(
                TmdbEpisodeSaveRequest(
                    episodeNumber = 1,
                    runtimeMinutes = 57,
                    language = Language.RU,
                    name = "Доброе утро, мисс Кобел",
                ),
            ),
        )
        episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 1)))
        tmdbTitles.saveEpisodes(
            tmdbTitleId(),
            seasonNumber = 1,
            episodes = listOf(
                TmdbEpisodeSaveRequest(
                    episodeNumber = 1,
                    runtimeMinutes = 57,
                    language = Language.EN,
                    name = "Good News About Hell",
                ),
            ),
        )

        assertEquals("Доброе утро, мисс Кобел", episodes.texts(listOf(row.id), Language.RU)[row.id]?.name)
        assertEquals("Good News About Hell", episodes.texts(listOf(row.id), Language.EN)[row.id]?.name)
        // `texts` answers one language at a time: the English row is a separate call.
        assertEquals(1, episodes.texts(listOf(row.id), Language.RU).size)
    }
}
