package database

import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.TmdbRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.entity.TitleTranslation
import com.github.korurg.feature.episodes.EpisodeNameParser
import com.github.korurg.feature.episodes.TorrentEpisodeService
import com.github.korurg.feature.episodes.domain.EpisodeRef
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.tmdb.domain.TmdbSeason
import com.github.korurg.torrserver.api.response.TorrentFile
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The series block against the real changelog: episodes keyed by season and number,
 * files mapped to them, and progress read back per episode.
 *
 * The point of the tests is the three-way join the card depends on — catalog episodes,
 * torrent files and watch history — and that each of the three can be missing.
 */
class EpisodeRepositoryTest {

    private val directory = Files.createTempDirectory("kmovie-episodes")
    private val databasePath = directory.resolve("kmovie.db")
    private val hash = "08ada5a7a6183aae1e09d831df6748d566095a10"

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
    private val progress: WatchProgressRepository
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
        progress = WatchProgressRepository(sql)
        service = TorrentEpisodeService(episodes, progress)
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

    private fun torrent(vararg paths: String): List<TorrentFile> =
        paths.mapIndexed { index, path -> TorrentFile(id = index + 1, path = path, length = 1_000L * (index + 1)) }

    /** A torrent whose files have explicit sizes, for tests about which file is picked. */
    private fun torrent(vararg files: Pair<String, Long>): List<TorrentFile> =
        files.mapIndexed { index, (path, length) -> TorrentFile(id = index + 1, path = path, length = length) }

    @Test
    fun `episodes are keyed by season and number and keep their id`() {
        val titleId = series()

        val first = episodes.saveEpisodes(titleId, listOf(EpisodeRef(1, 1), EpisodeRef(1, 2)))
        val second = episodes.saveEpisodes(titleId, listOf(EpisodeRef(1, 1), EpisodeRef(1, 3)))

        assertEquals(3, episodes.episodesOf(titleId).size)
        assertEquals(first.first().id, second.first().id, "an episode keeps its row across saves")
        assertEquals(listOf(1, 2, 3), episodes.episodesOf(titleId).map { it.episodeNumber })
    }

    @Test
    fun `a file mapping points at the episode and survives a re-parse`() {
        val titleId = series()
        val episode = episodes.saveEpisodes(titleId, listOf(EpisodeRef(1, 4))).single()

        episodes.saveFileMapping(episode.id, hash, "S01E04.mkv", 4, EpisodeNameParser.VERSION)
        episodes.saveFileMapping(episode.id, hash, "S01E04.mkv", 9, EpisodeNameParser.VERSION)

        val mapping = assertNotNull(episodes.fileMapping(hash, "S01E04.mkv"))
        assertEquals(episode.id, mapping.episode.id)
        assertEquals(9, mapping.fileIndex, "the id follows the current file list")
    }

    @Test
    fun `mapping a pack creates the episodes it names`() = runBlocking {
        val titleId = series()
        val files = torrent("Show/S01E01.mkv", "Show/S01E02.mkv", "Show/S01E03.mkv", "Show/notes.txt")

        val written = service.mapFiles(titleId, hash, files)

        assertEquals(3, written, "a non-video file is not an episode")
        assertEquals(listOf(1, 2, 3), episodes.episodesOf(titleId).map { it.episodeNumber })
        assertEquals(files[1].path, assertNotNull(episodes.fileMapping(hash, "Show/S01E02.mkv")).filePath)
    }

    @Test
    fun `the series block merges catalog, files and progress`() = runBlocking {
        val titleId = series()
        val files = torrent("Show/S01E01.mkv", "Show/S01E02.mkv")
        service.mapFiles(titleId, hash, files)
        val first = assertNotNull(episodes.fileMapping(hash, "Show/S01E01.mkv")).episode
        progress.savePosition(hash, "Show/S01E01.mkv", 1, 100, 1000, finished = true, episodeId = first.id)
        assertEquals(
            first.id,
            assertNotNull(progress.find(hash, "Show/S01E01.mkv")).episodeId,
            "the playhead remembers which episode it belongs to",
        )

        val block = service.seriesBlock(
            titleId = titleId,
            catalog = listOf(TmdbSeason(1, "Сезон 1", 9, 2022, null)),
            filesByHash = mapOf(hash to files),
            language = Language.RU,
        )

        val season = block.seasons.single()
        assertEquals(9, season.knownEpisodes)
        assertEquals(2, season.availableEpisodes)
        assertEquals(listOf(1), season.episodes.filter { it.progress?.watchedToEnd == true }.map { it.ref.episode })
        // Episode 1 is finished, so the series continues at episode 2: the first
        // available episode that is not watched to the end.
        assertEquals(2, block.continueWatching?.ref?.episode)
    }

    @Test
    fun `a finished episode continues at the next one`() = runBlocking {
        val titleId = series()
        val files = torrent("Show/S01E01.mkv", "Show/S01E02.mkv", "Show/S01E03.mkv")
        service.mapFiles(titleId, hash, files)
        val first = assertNotNull(episodes.fileMapping(hash, "Show/S01E01.mkv")).episode
        progress.savePosition(hash, "Show/S01E01.mkv", 1, 0, 1000, finished = true, episodeId = first.id)

        val block = service.seriesBlock(
            titleId = titleId,
            catalog = listOf(TmdbSeason(1, "Сезон 1", 3, 2022, null)),
            filesByHash = mapOf(hash to files),
            language = Language.RU,
        )

        // Episode 1 was watched to the end: continuing means episode 2, not starting
        // the finished first episode over again.
        assertEquals(2, block.continueWatching?.ref?.episode)
    }

    @Test
    fun `a half-watched episode wins over the next unwatched one`() = runBlocking {
        val titleId = series()
        val files = torrent("Show/S01E01.mkv", "Show/S01E02.mkv", "Show/S01E03.mkv")
        service.mapFiles(titleId, hash, files)
        val first = assertNotNull(episodes.fileMapping(hash, "Show/S01E01.mkv")).episode
        val second = assertNotNull(episodes.fileMapping(hash, "Show/S01E02.mkv")).episode
        progress.savePosition(hash, "Show/S01E01.mkv", 1, 0, 1000, finished = true, episodeId = first.id)
        progress.savePosition(hash, "Show/S01E02.mkv", 2, 120, 1000, finished = false, episodeId = second.id)

        val block = service.seriesBlock(
            titleId = titleId,
            catalog = listOf(TmdbSeason(1, "Сезон 1", 3, 2022, null)),
            filesByHash = mapOf(hash to files),
            language = Language.RU,
        )

        assertEquals(2, block.continueWatching?.ref?.episode)
    }

    @Test
    fun `the continued file of a pack is the episode, not the largest video`() = runBlocking {
        val titleId = series()
        // The last episode is deliberately the largest file: picking by size starts it.
        val files = torrent(
            "Show/S01E01.mkv" to 500,
            "Show/S01E02.mkv" to 600,
            "Show/S01E03.mkv" to 5_000,
        )

        val file = assertNotNull(
            service.startFile(titleId, hash, files, EpisodeRef(season = 1, episode = 1))
        )

        assertEquals("Show/S01E01.mkv", file.path)
    }

    @Test
    fun `a fresh series pack starts at its first episode`() = runBlocking {
        val titleId = series()
        val files = torrent(
            "Show/S01E01.mkv" to 500,
            "Show/S01E02.mkv" to 600,
            "Show/S01E03.mkv" to 5_000,
        )

        // Nothing was watched yet, so there is no episode to continue at: the pack
        // still starts at episode 1 instead of its largest file.
        val file = assertNotNull(service.startFile(titleId, hash, files, continued = null))

        assertEquals("Show/S01E01.mkv", file.path)
    }

    @Test
    fun `a pack without the continued episode starts at the earliest one it holds`() = runBlocking {
        val titleId = series()
        val files = torrent(
            "Show/S01E02.mkv" to 500,
            "Show/S01E03.mkv" to 5_000,
        )

        val file = assertNotNull(
            service.startFile(titleId, hash, files, EpisodeRef(season = 1, episode = 1))
        )

        assertEquals("Show/S01E02.mkv", file.path)
    }

    @Test
    fun `a file the parser cannot place leaves the start file unknown`() = runBlocking {
        val titleId = series()
        val files = torrent("Show/pilot.mkv", "Show/finale.mkv")

        assertNull(service.startFile(titleId, hash, files, EpisodeRef(season = 1, episode = 1)))
    }

    @Test
    fun `a pack with number-first folders and release indexes maps every episode`() = runBlocking {
        val titleId = series()
        // The layout of a real Russian pack: `1 Сезон/1-01. Роза.mkv`.
        val files = torrent(
            "Доктор Кто. Сериал. Все сезоны (AVC)/1 Сезон/1-01. Роза.mkv",
            "Доктор Кто. Сериал. Все сезоны (AVC)/1 Сезон/1-02. Конец света.mkv",
            "Доктор Кто. Сериал. Все сезоны (AVC)/2 Сезон/2-00. Рождественское вторжение.mkv",
            "Доктор Кто. Сериал. Все сезоны (AVC)/2 Сезон/2-05. Восстание киберлюдей.mkv",
        )

        val written = service.mapFiles(titleId, hash, files)

        assertEquals(4, written, "every file of the pack is an episode")
        assertEquals(
            listOf(1 to 1, 1 to 2, 2 to 0, 2 to 5),
            episodes.episodesOf(titleId).map { it.seasonNumber to it.episodeNumber },
        )
        assertEquals(
            "Доктор Кто. Сериал. Все сезоны (AVC)/1 Сезон/1-02. Конец света.mkv",
            assertNotNull(
                episodes.fileMapping(hash, "Доктор Кто. Сериал. Все сезоны (AVC)/1 Сезон/1-02. Конец света.mkv")
            ).filePath,
        )
    }

    @Test
    fun `a special with episode zero survives a catalog merge`() = runBlocking {
        val titleId = series()
        val files = torrent(
            "Show/2 Сезон/2-00. Special.mkv",
            "Show/2 Сезон/2-01. First.mkv",
        )
        service.mapFiles(titleId, hash, files)

        val block = service.seriesBlock(
            titleId = titleId,
            catalog = listOf(TmdbSeason(2, "Сезон 2", 2, 2006, null)),
            filesByHash = mapOf(hash to files),
            language = Language.RU,
        )

        val season = block.seasons.single()
        // TMDB numbers from 1, so the special is an extra and keeps its own row
        // instead of being dropped by the catalog merge. Number 0 sorts first, which
        // is where a season-opening special belongs.
        assertEquals(listOf(0, 1, 2), season.episodes.map { it.ref.episode })
        // The special and the first episode have files; episode 2 the catalog expects
        // is not in this release, which is exactly what the block says.
        assertEquals(2, season.availableEpisodes)
        assertTrue(season.episodes.single { it.ref.episode == 2 }.filePath == null)
    }

    @Test
    fun `a catalog season with no file is listed as missing`() = runBlocking {
        val titleId = series()
        service.mapFiles(titleId, hash, torrent("Show/S01E01.mkv"))

        val block = service.seriesBlock(
            titleId = titleId,
            catalog = listOf(
                TmdbSeason(1, "Сезон 1", 9, 2022, null),
                TmdbSeason(2, "Сезон 2", 10, 2025, null),
            ),
            filesByHash = mapOf(hash to torrent("Show/S01E01.mkv")),
            language = Language.RU,
        )

        assertEquals(listOf(1, 2), block.seasons.map { it.season })
        assertEquals(0, block.seasons[1].availableEpisodes)
        assertEquals(10, block.seasons[1].knownEpisodes)
    }

    @Test
    fun `without a catalog the files are the catalog`() = runBlocking {
        val titleId = series()
        val files = torrent("Show/Season 2/03.mkv", "Show/Season 2/04.mkv")
        service.mapFiles(titleId, hash, files)

        val block = service.seriesBlock(
            titleId = titleId,
            catalog = emptyList(),
            filesByHash = mapOf(hash to files),
            language = Language.RU,
        )

        val season = block.seasons.single()
        assertEquals(2, season.season, "the season comes from the folder")
        assertEquals(2, season.availableEpisodes)
        assertEquals(2, season.knownEpisodes)
        assertNull(season.episodes.first().name, "no metadata means no episode names")
        assertTrue(season.episodes.all { it.available })
    }

    @Test
    fun `a catalog season lists every episode without a file`() = runBlocking {
        val titleId = series()

        val block = service.seriesBlock(
            titleId = titleId,
            catalog = listOf(TmdbSeason(1, "Сезон 1", 3, 2022, null)),
            filesByHash = emptyMap(),
            language = Language.RU,
        )

        val season = block.seasons.single()
        assertEquals(3, season.episodes.size, "all three episodes are listed")
        assertEquals(listOf(1, 2, 3), season.episodes.map { it.ref.episode })
        assertTrue(season.episodes.none { it.available }, "nothing is playable without a torrent")
        assertEquals(0, season.availableEpisodes)
        assertNull(block.continueWatching)
    }

    @Test
    fun `a resume note names its episode even when no torrent holds it`() = runBlocking {
        val titleId = series()

        val block = service.seriesBlock(
            titleId = titleId,
            catalog = emptyList(),
            filesByHash = emptyMap(),
            language = Language.RU,
            resumeFile = com.github.korurg.feature.episodes.domain.TitleCard.ResumeFile(
                torrentHash = hash,
                filePath = "Show/S02E04.mkv",
                fileName = "Show/S02E04.mkv",
            ),
        )

        val season = block.seasons.single()
        assertEquals(2, season.season)
        assertEquals(listOf(4), season.episodes.map { it.ref.episode })
        assertTrue(season.episodes.none { it.available })
    }

    @Test
    fun `an unmapped file leaves the episode without a file`() = runBlocking {
        val titleId = series()
        // A pack whose names say nothing: the episodes exist in the catalog only.
        service.mapFiles(titleId, hash, torrent("Show/pilot.mkv", "Show/finale.mkv"))
        episodes.saveEpisodes(titleId, listOf(EpisodeRef(1, 1)))

        val block = service.seriesBlock(
            titleId = titleId,
            catalog = listOf(TmdbSeason(1, "Сезон 1", 1, 2022, null)),
            filesByHash = mapOf(hash to torrent("Show/pilot.mkv")),
            language = Language.RU,
        )

        assertNull(block.continueWatching, "nothing playable means nothing to continue")
        assertEquals(0, block.seasons.single().availableEpisodes)
    }

    /**
     * The reported pack: `Sherlock.s01ep01` with no `E` was read as a season pack, so
     * each season became one row with no episode number and every file of the season
     * pointed at it. Since the parser reads `ep`, the files must land on their own
     * episodes and the leftover season row must not be listed.
     */
    @Test
    fun `the ep spelling maps every file of a season and drops the old season row`() = runBlocking {
        val titleId = series()
        val files = torrent(
            "Sherlock S1-3 BDRip 1080p [Lizard]/Sherlock.s01ep01.BDRip.1080p.lizard-SOFCJ.mkv",
            "Sherlock S1-3 BDRip 1080p [Lizard]/Sherlock.s01ep02.BDRip.1080p.lizard-SOFCJ.mkv",
            "Sherlock S1-3 BDRip 1080p [Lizard]/Sherlock.s02ep01.BDRip.1080p.lizard-SOFCJ.mkv",
        )
        // What the older parser stored: one season row per season, all files pointing
        // at it, and a playhead recorded against the row of season 1.
        val staleSeason = episodes.saveEpisodes(titleId, listOf(EpisodeRef(1, null), EpisodeRef(2, null)))
        files.take(2).forEachIndexed { index, file ->
            episodes.saveFileMapping(staleSeason.first().id, hash, file.path, file.id, 2)
            progress.savePosition(hash, file.path, file.id, 120, 1000, finished = false, episodeId = staleSeason.first().id)
        }
        episodes.saveFileMapping(staleSeason.last().id, hash, files.last().path, files.last().id, 2)

        val written = service.mapFiles(titleId, hash, files)

        assertEquals(3, written, "every file of the pack is an episode")
        assertEquals(
            listOf(1 to 1, 1 to 2, 2 to 1),
            episodes.episodesOf(titleId).map { it.seasonNumber to it.episodeNumber },
            "the leftover season rows are gone and the files have their own episodes",
        )
        val playhead = assertNotNull(progress.find(hash, files.first().path))
        assertEquals(
            assertNotNull(episodes.fileMapping(hash, files.first().path)).episode.id,
            playhead.episodeId,
            "the playhead follows the file to the episode it now plays",
        )
        assertEquals(120, playhead.positionSeconds, "moving the episode keeps the position")

        val block = service.seriesBlock(
            titleId = titleId,
            catalog = emptyList(),
            filesByHash = mapOf(hash to files),
            language = Language.RU,
        )
        assertEquals(listOf(1, 2), block.seasons.map { it.season })
        assertEquals(
            listOf(listOf(1, 2), listOf(1)),
            block.seasons.map { season -> season.episodes.map { it.ref.episode } },
        )
        assertTrue(block.seasons.all { season -> season.episodes.all { it.available } })
    }
}
