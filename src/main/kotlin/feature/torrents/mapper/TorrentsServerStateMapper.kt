package com.github.korurg.feature.torrents.mapper

import com.github.korurg.feature.torrents.domain.TorrentsServerState
import com.github.korurg.feature.torrserver.domain.TorrServerState

/** Maps the TorrServer lifecycle to the torrents screen's own state model. */
fun TorrServerState.toTorrentsServerState(): TorrentsServerState = when (this) {
    TorrServerState.Idle -> TorrentsServerState.Idle
    is TorrServerState.Preparing -> TorrentsServerState.Preparing(messageKey, detail)
    is TorrServerState.Running -> TorrentsServerState.Running(version, managed)
    is TorrServerState.Failed -> TorrentsServerState.Failed(messageKey, detail)
}
