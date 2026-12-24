package com.github.korurg.feature.torrents.mapper

import com.github.korurg.feature.torrents.domain.TorrentAddFailure
import com.github.korurg.feature.torrents.domain.TorrentAddOutcome
import com.github.korurg.feature.torrserver.domain.AddTorrentFailure
import com.github.korurg.feature.torrserver.domain.AddTorrentResult

/** Maps the library add result to the torrents screen outcome. */
fun AddTorrentResult.toTorrentAddOutcome(): TorrentAddOutcome = when (this) {
    is AddTorrentResult.Ready -> TorrentAddOutcome.Ready(status.hash, video)
    is AddTorrentResult.NoVideo -> TorrentAddOutcome.NoVideo
    is AddTorrentResult.Failed -> TorrentAddOutcome.Failed(reason.toTorrentAddFailure())
}

private fun AddTorrentFailure.toTorrentAddFailure(): TorrentAddFailure = when (this) {
    AddTorrentFailure.NO_LINK -> TorrentAddFailure.NO_LINK
    AddTorrentFailure.IN_PROGRESS -> TorrentAddFailure.IN_PROGRESS
    AddTorrentFailure.SERVER_UNAVAILABLE -> TorrentAddFailure.SERVER_UNAVAILABLE
    AddTorrentFailure.REQUEST_REJECTED -> TorrentAddFailure.REQUEST_REJECTED
    AddTorrentFailure.UNEXPECTED -> TorrentAddFailure.UNEXPECTED
}
