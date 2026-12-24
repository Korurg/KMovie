package com.github.korurg.feature.collection.mapper

import com.github.korurg.feature.torrserver.domain.TorrServerState

/** Whether collection playback can start now, from the TorrServer lifecycle state. */
internal fun TorrServerState.isPlaybackAvailable(): Boolean = this is TorrServerState.Running
