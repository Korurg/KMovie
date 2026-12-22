package com.github.korurg.di

import com.github.korurg.feature.collection.CollectionActionService
import com.github.korurg.feature.collection.domain.CollectionPlaybackPort
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.shared.playback.PlaybackRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.koin.dsl.module

/** Wires collection playback to the player and TorrServer state. */
fun collectionWiringModule() = module {
    single<CollectionPlaybackPort> {
        val playback = get<PlaybackService>()
        val torrServer = get<TorrServerService>()
        val scope = get<CoroutineScope>()
        val available = torrServer.state
            .map { state -> state is TorrServerState.Running }
            .stateIn(scope, SharingStarted.Eagerly, torrServer.state.value is TorrServerState.Running)
        object : CollectionPlaybackPort {
            override val available = available

            override fun play(request: PlaybackRequest) = playback.play(request)
        }
    }
    single { CollectionActionService(historyService = get(), progress = get(), playbackPort = get()) }
}
