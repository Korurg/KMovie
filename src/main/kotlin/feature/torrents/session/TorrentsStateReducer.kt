package com.github.korurg.feature.torrents.session

import com.github.korurg.feature.torrents.domain.TorrentAddFailure
import com.github.korurg.feature.torrents.domain.TorrentAddOutcome
import com.github.korurg.feature.torrents.domain.TorrentFilter
import com.github.korurg.feature.torrents.domain.TorrentsError
import com.github.korurg.feature.torrents.domain.TorrentsStats
import com.github.korurg.feature.torrents.domain.isValidTorrentLink
import com.github.korurg.feature.torrents.ui.TorrentsUiState
import com.github.korurg.shared.i18n.MessageKey

/** Recomputes the derived fields of the torrents screen state. */
internal fun TorrentsUiState.withDerived(cacheLimitBytes: Long): TorrentsUiState {
    val visible = torrents
        .filter { filter.matches(it) }
        .filter { torrent ->
            query.isBlank() ||
                torrent.displayTitle.contains(query, true) ||
                torrent.hash.contains(query, true)
        }
    val counts = TorrentFilter.entries.associateWith { candidate -> torrents.count { candidate.matches(it) } }
    val caching = torrents.count { it.state.inMemory }
    val worstCase = cacheLimitBytes * caching.coerceAtLeast(1)
    return copy(
        visibleTorrents = visible,
        filterCounts = counts,
        magnetLinkValid = isValidTorrentLink(magnetLink),
        stats = TorrentsStats(
            downloadSpeed = torrents.sumOf { it.downloadSpeed },
            uploadSpeed = torrents.sumOf { it.uploadSpeed },
            activeCount = torrents.count { it.state.inMemory },
            totalCount = torrents.size,
            cachingCount = caching,
            cacheBytes = storage.cacheBytes,
            freeBytes = storage.freeBytes,
            cacheLimitBytes = cacheLimitBytes,
            worstCaseBytes = worstCase,
            overBudget = storage.freeBytes > 0 && worstCase > storage.freeBytes,
        ),
    )
}

/** Maps a torrents error to its user-facing message. */
internal fun TorrentsError.toMessageKey(): MessageKey = when (this) {
    TorrentsError.UNAVAILABLE -> MessageKey.TORRSERVER_UNAVAILABLE
    TorrentsError.LIST_FAILED -> MessageKey.TORRSERVER_LIST_FAILED
}

/** Maps an add-torrent outcome to its notice. */
internal fun TorrentAddOutcome?.toNotice(): MessageKey? = when (this) {
    is TorrentAddOutcome.Ready -> MessageKey.TORRENT_ADDED

    TorrentAddOutcome.NoVideo -> MessageKey.TORRENT_ADDED_NO_VIDEO

    is TorrentAddOutcome.Failed -> when (reason) {
        TorrentAddFailure.NO_LINK -> MessageKey.TORRENT_NO_LINK
        TorrentAddFailure.IN_PROGRESS -> MessageKey.TORRENT_ADD_IN_PROGRESS
        TorrentAddFailure.SERVER_UNAVAILABLE -> MessageKey.TORRSERVER_UNAVAILABLE
        TorrentAddFailure.REQUEST_REJECTED -> MessageKey.TORRENT_ADD_FAILED
        TorrentAddFailure.UNEXPECTED -> MessageKey.TORRENT_ADD_FAILED
    }

    null -> MessageKey.TORRENT_ADD_FAILED
}
