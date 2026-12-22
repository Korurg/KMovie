package com.github.korurg.feature.home

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.PlaybackHistoryRepository
import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TitleLinksRepository
import com.github.korurg.database.TitleStatusRepository
import com.github.korurg.feature.home.domain.ContinueWatchingItem
import com.github.korurg.feature.home.mapper.ContinueWatchingMapper.cardIdentity
import com.github.korurg.feature.home.mapper.ContinueWatchingMapper.toItem
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.status.TitleStatus
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * Builds the home screen's "continue watching" list.
 *
 * It joins three tables: watch progress (what and how far), the release/torrent link
 * (where it came from, and its title) and the TMDB title (the localized name and the
 * poster). Everything is best-effort: a missing row just drops the poster, never the
 * resume point, because resuming is the useful part.
 */
class ContinueWatchingService(
    private val history: PlaybackHistoryRepository,
    private val releases: ReleaseTorrentRepository,
    private val links: TitleLinksRepository,
    private val titleStatuses: TitleStatusRepository,
    private val configurationService: ConfigurationService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun load(limit: Int = 8): List<ContinueWatchingItem> = withContext(ioDispatcher) {
        val historyRows = runCatching { history.recentHistory(limit * 3) }
            .onFailure { logger.error(it) { "database: cannot read watch history" } }
            .getOrDefault(emptyList())
        // One row per torrent: a series' episodes share a poster, and eight episodes
        // of the same show would fill the whole rail.
        val perTorrent = historyRows.distinctBy { it.torrentHash.lowercase() }
        if (perTorrent.isEmpty()) return@withContext emptyList()

        val hashes = perTorrent.map { it.torrentHash }
        val language = configurationService.appConfig.generalConfig.language
        val linked = runCatching { releases.linkedByHashes(hashes) }
            .onFailure { logger.error(it) { "database: cannot read linked releases" } }
            .getOrDefault(emptyMap())
        // Titles are resolved once for every release behind a torrent, not only the
        // one the torrent list happens to show: the TMDB link may sit on another.
        val titleByHash = runCatching { history.titlesByHashes(hashes) }
            .onFailure { logger.error(it) { "database: cannot read titles by torrent hash" } }
            .getOrDefault(emptyMap())
        val titles = titleByHash.values.associateBy { it.id }
        // Titles the user put aside (planned, dropped, postponed) stay in the
        // collection but are not something to "continue watching" on the home rail.
        val statuses = if (titles.isEmpty()) {
            emptyMap()
        } else {
            runCatching { titleStatuses.findAll(titles.keys) }
                .onFailure { logger.error(it) { "database: cannot read title statuses" } }
                .getOrDefault(emptyMap())
        }
        val visibleTorrents = perTorrent.filter { row ->
            val status = titleByHash[row.torrentHash.lowercase()]?.let { statuses[it.id]?.status }
            status !in HIDDEN_FROM_CONTINUE
        }
        // One query for every language of every poster title, then one lookup per
        // card: the current language, with the fallback language standing in when the
        // current one was never fetched.
        val translations = if (titles.isEmpty()) {
            emptyMap()
        } else {
            runCatching { links.translations(titles.keys) }
                .onFailure { logger.error(it) { "database: cannot read title translations" } }
                .getOrDefault(emptyMap())
        }

        val cards = visibleTorrents.map { row ->
            val hash = row.torrentHash.lowercase()
            val torrentRelease = linked[hash]?.release
            val poster = titleByHash[hash]
            val titleText = poster?.let { title ->
                val rows = translations[title.id].orEmpty()
                rows[language]?.name ?: rows[Language.FALLBACK]?.name
            }
            row.toItem(torrentRelease, poster, titleText)
        }
        // The hash is not the whole identity of a film: the same title downloaded
        // twice (two trackers, a re-pack) is two torrents and would otherwise take
        // two neighbouring slots. The stored title — else the name parsed out of the
        // release — is what collapses the copies. The history comes most recent
        // first, so the copy the user would resume is the one that stays.
        cards.distinctBy { it.cardIdentity(titleByHash) }
            .take(limit)
    }

    private companion object {
        /** Statuses that take a title off the continue-watching rail. */
        val HIDDEN_FROM_CONTINUE = setOf(
            TitleStatus.PLANNED,
            TitleStatus.DROPPED,
            TitleStatus.POSTPONED,
        )
    }
}
