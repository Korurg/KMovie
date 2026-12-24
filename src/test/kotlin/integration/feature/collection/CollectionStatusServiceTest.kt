package com.github.korurg.integration.feature.collection

import com.github.korurg.database.CollectionRepository
import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.PlaybackHistoryRepository
import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TitleLinksRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.TitleStatusRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.EpisodeKey
import com.github.korurg.database.domain.application.TitleSaveRequest
import com.github.korurg.database.domain.application.TitleTranslation
import com.github.korurg.database.domain.application.WatchPositionUpdate
import com.github.korurg.database.domain.application.WatchStartRequest
import com.github.korurg.feature.collection.CollectionService
import com.github.korurg.feature.collection.catalog.CollectionCatalogService
import com.github.korurg.feature.collection.domain.TitleStatusState
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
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
import kotlin.test.assertNull

/**
 * Collection statuses against the real changelog: manual choices and playback
 * events write one stored status, while favourite stays independent; finishing
 * films and series moves the status automatically.
 */
class CollectionStatusServiceTest {

    private val directory = Files.createTempDirectory("kmovie-collection-status")
    private val databasePath = directory.resolve("kmovie.db")

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
            connectionInitSql = "PRAGMA foreign_keys = ON"
        },
    )

    private val statuses: TitleStatusRepository
    private val titles: TitleRepository
    private val episodes: EpisodeRepository
    private val progress: WatchProgressRepository
    private val tmdbTitles: TmdbTitleRepository
    private val links: TitleLinksRepository
    private val releases: ReleaseTorrentRepository
    private val collection: CollectionRepository
    private val playbackHistory: PlaybackHistoryRepository
    private val scope = CoroutineScope(SupervisorJob() + testUnconfinedDispatcher())
    private val playback = RecordingPlayback()
    private val torrServerState = MutableStateFlow<TorrServerState>(TorrServerState.Running("1.0", true))
    private val torrServer = torrServerService(torrServerState)
    private val service: CollectionService

    init {
        dataSource.connection.use { connection ->
            val database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(JdbcConnection(connection))
            Liquibase("db/changelog/db.changelog-master.yaml", ClassLoaderResourceAccessor(), database)
                .use { it.update(Contexts(), LabelExpression()) }
        }
        val client: KSqlClient = newKSqlClient {
            setDialect(SQLiteDialect())
            setConnectionManager(ConnectionManager.simpleConnectionManager(dataSource))
        }
        statuses = TitleStatusRepository(client)
        titles = TitleRepository(client)
        episodes = EpisodeRepository(client)
        progress = WatchProgressRepository(client)
        tmdbTitles = TmdbTitleRepository(client)
        links = TitleLinksRepository(client)
        releases = ReleaseTorrentRepository(client)
        collection = CollectionRepository(client)
        playbackHistory = PlaybackHistoryRepository(client)
        service = CollectionService(
            catalog = CollectionCatalogService(
                statuses = statuses,
                titles = titles,
                links = links,
                progress = progress,
                collection = collection,
                history = playbackHistory,
            ),
            playback = playback.service,
            torrServer = torrServer,
            scope = scope,
            language = { Language.RU },
        )
    }

    @AfterTest
    fun cleanUp() {
        scope.cancel()
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    private fun saveMovie(name: String = "Sintel"): Long = titles.saveReleaseTitle(MediaType.MOVIE, name, 2010).id

    private fun saveSeries(tmdbId: Long, tmdbStatus: String, name: String = "Series"): Long {
        val title = titles.saveTitle(
            TitleSaveRequest(
                mediaType = MediaType.TV,
                tmdbId = tmdbId,
                translation = TitleTranslation(Language.RU, name, null, null),
                posterPath = null,
                backdropPath = null,
                releaseYear = 2020,
                voteAverage = null,
            ),
        )
        dataSource.connection.use { connection ->
            connection.prepareStatement("UPDATE tmdb_title SET status = ? WHERE tmdb_id = ?").use { statement ->
                statement.setString(1, tmdbStatus)
                statement.setLong(2, tmdbId)
                statement.executeUpdate()
            }
        }
        return title.id
    }

    private fun saveEpisodes(titleId: Long, count: Int): List<Long> =
        episodes.saveEpisodes(titleId, (1..count).map { EpisodeKey(season = 1, episode = it) }).map { it.id }

    private fun markFinished(episodeId: Long, file: String) {
        val hash = "hash-$file"
        progress.markWatched(WatchStartRequest(hash, file, fileIndex = 1, episodeId = episodeId))
        progress.savePosition(
            WatchPositionUpdate(
                torrentHash = hash,
                filePath = file,
                fileIndex = 1,
                positionSeconds = 90,
                durationSeconds = 100,
                finished = true,
                episodeId = episodeId,
            ),
        )
    }

    @Test
    fun `an untouched title has an empty state`() = runBlocking {
        assertEquals(TitleStatusState(), service.stateOf(saveMovie()))
    }

    @Test
    fun `status and favorite are stored and updated independently`() = runBlocking {
        val titleId = saveMovie()

        assertEquals(TitleStatusState(TitleStatus.PLANNED, false), service.setStatus(titleId, TitleStatus.PLANNED))
        assertEquals(
            TitleStatusState(TitleStatus.PLANNED, true),
            service.setFavorite(titleId, true),
        )
        assertEquals(
            TitleStatusState(TitleStatus.DROPPED, true),
            service.setStatus(titleId, TitleStatus.DROPPED),
        )
        assertEquals(TitleStatusState(TitleStatus.DROPPED, false), service.setFavorite(titleId, false))
        assertEquals(TitleStatusState(TitleStatus.DROPPED, false), service.stateOf(titleId))
    }

    @Test
    fun `clearing favorite of an uncategorized title removes the row`() = runBlocking {
        val titleId = saveMovie()
        assertEquals(TitleStatusState(favorite = true), service.setFavorite(titleId, true))

        assertEquals(TitleStatusState(), service.setFavorite(titleId, false))
        assertNull(statuses.find(titleId))
    }

    @Test
    fun `starting playback moves a watched title to watching and keeps favorite`() = runBlocking {
        val titleId = saveMovie()
        service.setStatus(titleId, TitleStatus.WATCHED)
        service.setFavorite(titleId, true)

        service.onPlaybackStarted(titleId)

        assertEquals(TitleStatusState(TitleStatus.WATCHING, true), service.stateOf(titleId))
    }

    @Test
    fun `finishing a film marks it watched`() = runBlocking {
        val titleId = saveMovie()
        service.onPlaybackStarted(titleId)

        service.onPlaybackFinished(titleId)

        assertEquals(TitleStatus.WATCHED, service.stateOf(titleId).status)
    }

    @Test
    fun `finishing a part of a series keeps it watching`() = runBlocking {
        val titleId = saveSeries(tmdbId = 101, tmdbStatus = "Returning Series")
        val episodeIds = saveEpisodes(titleId, count = 2)
        markFinished(episodeIds.first(), "S01E01.mkv")

        service.onPlaybackStarted(titleId)
        service.onPlaybackFinished(titleId)

        assertEquals(TitleStatus.WATCHING, service.stateOf(titleId).status)
    }

    @Test
    fun `finishing every episode of an ongoing series awaits continuation`() = runBlocking {
        val titleId = saveSeries(tmdbId = 102, tmdbStatus = "Returning Series")
        val episodeIds = saveEpisodes(titleId, count = 2)
        markFinished(episodeIds[0], "S01E01.mkv")
        markFinished(episodeIds[1], "S01E02.mkv")

        service.onPlaybackFinished(titleId)

        assertEquals(TitleStatus.AWAITING, service.stateOf(titleId).status)
    }

    @Test
    fun `finishing every episode of an ended series marks it watched`() = runBlocking {
        val titleId = saveSeries(tmdbId = 103, tmdbStatus = "Ended")
        val episodeIds = saveEpisodes(titleId, count = 2)
        markFinished(episodeIds[0], "S01E01.mkv")
        markFinished(episodeIds[1], "S01E02.mkv")

        service.onPlaybackFinished(titleId)

        assertEquals(TitleStatus.WATCHED, service.stateOf(titleId).status)
    }

    @Test
    fun `a canceled series with every episode watched is watched`() = runBlocking {
        val titleId = saveSeries(tmdbId = 104, tmdbStatus = "Canceled")
        val episodeIds = saveEpisodes(titleId, count = 1)
        markFinished(episodeIds.single(), "S01E01.mkv")

        service.onPlaybackFinished(titleId)

        assertEquals(TitleStatus.WATCHED, service.stateOf(titleId).status)
    }

    @Test
    fun `an unknown title does not break playback transitions`() = runBlocking {
        val missingId = 999_999L

        service.onPlaybackStarted(missingId)
        service.onPlaybackFinished(missingId)

        assertNull(statuses.find(missingId))
    }
}
