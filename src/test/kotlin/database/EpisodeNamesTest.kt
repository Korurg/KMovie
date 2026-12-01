package database

import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.TmdbRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.entity.TitleTranslation
import com.github.korurg.feature.episodes.TorrentEpisodeService
import com.github.korurg.feature.episodes.domain.EpisodeRef
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.tmdb.domain.TmdbSeason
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
        }
    )

    private val sql: KSqlClient
    private val titles: TmdbRepository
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
        titles = TmdbRepository(sql)
        episodes = EpisodeRepository(sql)
        service = TorrentEpisodeService(episodes, WatchProgressRepository(sql))
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    private fun series(): Long = titles.saveTitle(
        mediaType = MediaType.TV,
        tmdbId = 95396,
        translation = TitleTranslation(Language.RU, "Разделение", "Severance", null),
        posterPath = null,
        backdropPath = null,
        releaseYear = 2022,
        voteAverage = 8.7,
    ).id

    @Test
    fun `a stored name is shown for an episode no file holds`() = runBlocking {
        val titleId = series()
        val rows = episodes.saveEpisodes(titleId, listOf(EpisodeRef(1, 1), EpisodeRef(1, 2)))
        episodes.saveText(rows[0].id, Language.RU, "Доброе утро, мисс Кобел", null, "2022-02-18", 57)
        episodes.saveText(rows[1].id, Language.RU, "Половина времени", null, "2022-02-25", 53)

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
    }

    @Test
    fun `a name is stored per language and does not overwrite another language`() {
        val titleId = series()
        val row = episodes.saveEpisodes(titleId, listOf(EpisodeRef(1, 1))).single()

        episodes.saveText(row.id, Language.RU, "Доброе утро, мисс Кобел", null, null, 57)
        episodes.saveText(row.id, Language.EN, "Good News About Hell", null, null, 57)

        assertEquals("Доброе утро, мисс Кобел", episodes.texts(listOf(row.id), Language.RU)[row.id]?.name)
        assertEquals("Good News About Hell", episodes.texts(listOf(row.id), Language.EN)[row.id]?.name)
        // `texts` answers one language at a time: the English row is a separate call.
        assertEquals(1, episodes.texts(listOf(row.id), Language.RU).size)
    }
}
