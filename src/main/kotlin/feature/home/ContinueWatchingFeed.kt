package com.github.korurg.feature.home

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TmdbRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.home.ContinueWatchingMapper.toItem
import com.github.korurg.feature.home.domain.ContinueWatchingItem
import com.github.korurg.shared.language.Language
import io.github.oshai.kotlinlogging.KotlinLogging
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
class ContinueWatchingFeed(
    private val progress: WatchProgressRepository,
    private val releases: ReleaseTorrentRepository,
    private val tmdb: TmdbRepository,
    private val language: () -> Language,
) {
    suspend fun load(limit: Int = 8): List<ContinueWatchingItem> = withContext(Dispatchers.IO) {
        val history = runCatching { progress.history(limit = limit * 3) }
            .onFailure { logger.warn(it) { "database: cannot read watch history" } }
            .getOrDefault(emptyList())
        // One card per torrent: a series' episodes share a poster, and eight episodes
        // of the same show would fill the whole rail.
        val perTorrent = history.distinctBy { it.torrentHash }.take(limit)
        if (perTorrent.isEmpty()) return@withContext emptyList()

        val hashes = perTorrent.map { it.torrentHash }
        val language = language()
        val linked = runCatching { releases.linkedByHashes(hashes) }
            .getOrDefault(emptyMap())
        // Posters are searched across every release behind a torrent, not only the
        // one the torrent list happens to show: the TMDB link may sit on another.
        val torrentReleases = runCatching { releases.releasesByHashes(hashes) }
            .getOrDefault(emptyMap())
        val releaseIds = torrentReleases.mapValues { (_, list) -> list.map { it.id } }
        // The link rows already carry the title's own columns (paths, year), which is
        // what the poster needs; only the localized name comes from translations.
        val titles = runCatching { tmdb.titlesByReleaseIds(releaseIds.values.flatten()) }
            .getOrDefault(emptyMap())
        // One query for every language of every poster title, then one lookup per
        // card: the current language, with the fallback language standing in when the
        // current one was never fetched.
        val translations = if (titles.isEmpty()) emptyMap() else {
            runCatching { tmdb.translations(titles.values.map { it.id }) }.getOrDefault(emptyMap())
        }

        perTorrent.map { row ->
            val torrentRelease = linked[row.torrentHash.lowercase()]?.release
            val poster = releaseIds[row.torrentHash.lowercase()].orEmpty()
                .firstNotNullOfOrNull { titles[it] }
            val titleText = poster?.let { title ->
                val rows = runCatching { tmdb.translations(title.id) }.getOrDefault(emptyMap())
                rows[language]?.title ?: rows[Language.FALLBACK]?.title
            }
            row.toItem(torrentRelease, poster, titleText, language)
        }
    }
}
