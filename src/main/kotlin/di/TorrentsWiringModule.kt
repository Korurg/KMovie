package com.github.korurg.di

import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.torrents.domain.TorrentAddFailure
import com.github.korurg.feature.torrents.domain.TorrentAddOutcome
import com.github.korurg.feature.torrents.domain.TorrentAddPort
import com.github.korurg.feature.torrents.domain.TorrentPlayPort
import com.github.korurg.feature.torrserver.domain.AddTorrentFailure
import com.github.korurg.feature.torrserver.domain.AddTorrentResult
import com.github.korurg.shared.episode.pickStart
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.torrent.TorrentFile
import org.koin.dsl.module

/** Wires the torrents screen to the library and playback features. */
fun torrentsWiringModule() = module {
    single<TorrentAddPort> {
        val library = get<LibraryAddService>()
        object : TorrentAddPort {
            override suspend fun addManual(link: String, title: String?): TorrentAddOutcome =
                when (val result = library.addManual(link, title, pick = { _, files -> files.pickStart() })) {
                    is AddTorrentResult.Ready -> TorrentAddOutcome.Ready(result.status.hash, result.video)
                    is AddTorrentResult.NoVideo -> TorrentAddOutcome.NoVideo
                    is AddTorrentResult.Failed -> TorrentAddOutcome.Failed(result.reason.toTorrentFailure())
                }
        }
    }
    single<TorrentPlayPort> {
        val playback = get<PlaybackService>()
        object : TorrentPlayPort {
            override fun play(torrentHash: String, file: TorrentFile) {
                playback.play(
                    PlaybackRequest(
                        torrentHash = torrentHash,
                        filePath = file.path,
                        fileIndex = file.id,
                        fallbackFile = file,
                    ),
                )
            }
        }
    }
}

private fun AddTorrentFailure.toTorrentFailure(): TorrentAddFailure = when (this) {
    AddTorrentFailure.NO_LINK -> TorrentAddFailure.NO_LINK
    AddTorrentFailure.IN_PROGRESS -> TorrentAddFailure.IN_PROGRESS
    AddTorrentFailure.SERVER_UNAVAILABLE -> TorrentAddFailure.SERVER_UNAVAILABLE
    AddTorrentFailure.REQUEST_REJECTED -> TorrentAddFailure.REQUEST_REJECTED
    AddTorrentFailure.UNEXPECTED -> TorrentAddFailure.UNEXPECTED
}
