package com.github.korurg.feature.episodes

import com.github.korurg.torrserver.api.response.TorrentFile
import com.github.korurg.torrserver.api.response.isVideo
import com.github.korurg.torrserver.api.response.pickVideo

/**
 * The file a new viewing starts with.
 *
 * A film answers the largest video, which is what [pickVideo] is for. A series pack
 * answers its earliest episode instead: the largest file of a pack is an arbitrary
 * episode, so size is the one thing that must not decide here.
 *
 * This sits above the wire model on purpose — reading an episode out of a name is
 * [EpisodeNameParser]'s job, and the transport package knows nothing about episodes.
 */
fun List<TorrentFile>.pickStart(): TorrentFile? {
    val episodes = filter { it.isVideo() }.mapNotNull { file ->
        val parsed = EpisodeNameParser.parse(file.path)
        val season = parsed.season ?: return@mapNotNull null
        val episode = parsed.episode ?: return@mapNotNull null
        Triple(season, episode, file)
    }
    return episodes.minWithOrNull(compareBy({ it.first }, { it.second }))?.third
        ?: pickVideo()
}
