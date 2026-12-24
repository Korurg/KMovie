package com.github.korurg.feature.torrents.domain

/** Whether the torrents screen shows loading placeholders instead of its content. */
internal fun isTorrentsLoading(initialListFinished: Boolean, serverState: TorrentsServerState): Boolean =
    !initialListFinished || serverState is TorrentsServerState.Idle || serverState is TorrentsServerState.Preparing
