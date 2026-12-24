package com.github.korurg.feature.title.domain

import com.github.korurg.feature.torrserver.domain.extractInfohash
import com.github.korurg.shared.episode.EpisodeNameParser
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.ranking.ReleaseEvaluation
import com.github.korurg.shared.release.SearchResult

/**
 * Whether this release can hold [ref].
 *
 * The tracker's season list is authoritative when present; otherwise the release
 * title supplies the season, and an unknown season stays eligible like it does in
 * the season filter. A title that names an episode or a short episode range must
 * contain the selected episode; a season pack or an unnumbered release does not
 * contradict it.
 */
fun SearchResult.matchesEpisode(ref: EpisodeRef): Boolean {
    if (seasons.isNotEmpty() && ref.season !in seasons) return false
    val parsed = EpisodeNameParser.parse(parserName())
    if (seasons.isEmpty() && parsed.season != null && parsed.season != ref.season) return false
    val target = ref.episode ?: return true
    val first = parsed.episode ?: return true
    val last = parsed.episodeEnd ?: first
    return target in first..last
}

/** Picks the highest-ranked release, preferring [bestKey] and then the evaluation score. */
fun pickBestRelease(
    items: List<SearchResult>,
    bestKey: String?,
    evaluations: Map<String, ReleaseEvaluation>,
): SearchResult? {
    if (items.isEmpty()) return null
    bestKey?.let { key -> items.firstOrNull { it.key == key }?.let { return it } }
    val scored = items.filter { it.key in evaluations }
    if (scored.isNotEmpty()) {
        return scored.maxByOrNull { evaluations.getValue(it.key).score } ?: items.first()
    }
    return items.first()
}

/** Picks the best release that has a torrent link and can hold [ref]. */
fun pickEpisodeRelease(
    items: List<SearchResult>,
    bestKey: String?,
    evaluations: Map<String, ReleaseEvaluation>,
    ref: EpisodeRef,
): SearchResult? = pickBestRelease(
    items = items.filter { it.torrentLink != null && it.matchesEpisode(ref) },
    bestKey = bestKey,
    evaluations = evaluations,
)

/** Whether this release is the torrent with [hash]. */
fun SearchResult.matchesTorrentHash(hash: String): Boolean =
    torrentLink?.let(::extractInfohash)?.equals(hash, ignoreCase = true) == true

/**
 * A release title has no file extension, while the shared parser expects a path and
 * strips the last extension. Replacing folder separators keeps the whole title in
 * one name, and the synthetic extension preserves episodes at the very end.
 */
private fun SearchResult.parserName(): String {
    val name = title.orEmpty().replace('/', ' ').replace('\\', ' ').trim()
    return if (name.isEmpty()) "" else "$name.mkv"
}
