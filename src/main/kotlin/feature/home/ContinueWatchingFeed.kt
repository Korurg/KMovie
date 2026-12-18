package com.github.korurg.feature.home

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.TitleRecord
import com.github.korurg.database.titlesByReleaseIds
import com.github.korurg.database.translations
import com.github.korurg.feature.home.ContinueWatchingMapper.toItem
import com.github.korurg.feature.home.domain.ContinueWatchingItem
import com.github.korurg.feature.jackett.ReleaseTitleParser
import com.github.korurg.shared.language.Language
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
class ContinueWatchingFeed(
    private val progress: WatchProgressRepository,
    private val releases: ReleaseTorrentRepository,
    private val tmdb: TitleRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val language: () -> Language,
) {
    suspend fun load(limit: Int = 8): List<ContinueWatchingItem> = withContext(ioDispatcher) {
        val history = runCatching { progress.history(limit = limit * 3) }
            .onFailure { logger.error(it) { "database: cannot read watch history" } }
            .getOrDefault(emptyList())
        // One row per torrent: a series' episodes share a poster, and eight episodes
        // of the same show would fill the whole rail.
        val perTorrent = history.distinctBy { it.torrentHash.lowercase() }
        if (perTorrent.isEmpty()) return@withContext emptyList()

        val hashes = perTorrent.map { it.torrentHash }
        val language = language()
        val linked = runCatching { releases.linkedByHashes(hashes) }
            .onFailure { logger.error(it) { "database: cannot read linked releases" } }
            .getOrDefault(emptyMap())
        // Posters are searched across every release behind a torrent, not only the
        // one the torrent list happens to show: the TMDB link may sit on another.
        val torrentReleases = runCatching { releases.releasesByHashes(hashes) }
            .onFailure { logger.error(it) { "database: cannot read releases by torrent hash" } }
            .getOrDefault(emptyMap())
        val releaseIds = torrentReleases.mapValues { (_, list) -> list.map { it.id } }
        // The link rows already carry the title's own columns (paths, year), which is
        // what the poster needs; only the localized name comes from translations.
        val titles = runCatching { tmdb.titlesByReleaseIds(releaseIds.values.flatten()) }
            .onFailure { logger.error(it) { "database: cannot read titles by release" } }
            .getOrDefault(emptyMap())
        // One query for every language of every poster title, then one lookup per
        // card: the current language, with the fallback language standing in when the
        // current one was never fetched.
        val translations = if (titles.isEmpty()) {
            emptyMap()
        } else {
            runCatching { tmdb.translations(titles.values.map { it.id }) }
                .onFailure { logger.error(it) { "database: cannot read title translations" } }
                .getOrDefault(emptyMap())
        }

        val cards = perTorrent.map { row ->
            val hash = row.torrentHash.lowercase()
            val torrentRelease = linked[hash]?.release
            val poster = releaseIds[hash].orEmpty()
                .firstNotNullOfOrNull { titles[it] }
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
        cards.distinctBy { it.cardIdentity(titlesByReleaseId = titles, releaseIdsByHash = releaseIds) }
            .take(limit)
    }
}

/**
 * Key that collapses copies of one film.
 *
 * The stored title is the strongest identity: two releases of "Дюна: Часть вторая"
 * are the same card even when their names differ. Without one, the name parsed out of
 * the release is the fallback, compared letter-and-digit only so punctuation and case
 * do not split the very same film.
 */
private fun ContinueWatchingItem.cardIdentity(
    titlesByReleaseId: Map<Long, TitleRecord>,
    releaseIdsByHash: Map<String, List<Long>>,
): String {
    val titleId = releaseIdsByHash[torrentHash.lowercase()].orEmpty()
        .firstNotNullOfOrNull { titlesByReleaseId[it]?.id }
    if (titleId != null) return "title:$titleId"
    return "name:" + ReleaseTitleParser.parse(title)
        .name
        .orEmpty()
        .filter { it.isLetterOrDigit() }
        .lowercase()
}
