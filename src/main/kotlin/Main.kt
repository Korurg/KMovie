package com.github.korurg

import androidx.compose.ui.window.application
import com.github.korurg.di.*
import com.github.korurg.torrserver.TorrentCleanupService
import com.github.korurg.torrserver.TorrServerService
import com.github.korurg.vlc.PlaybackService
import com.github.korurg.ui.MainWindow
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.mp.KoinPlatform.getKoin

object Main {

    @JvmStatic
    fun main(args: Array<String>) {
        startKoin {
            modules(
                databaseModule(),
                configurationModule(),
                serializationModule(),
                httpClientModule(),
                jackettModule(),
                torrServerModule(),
                playerModule()
            )
        }
        val torrServer = getKoin().get<TorrServerService>()
        val cleanup = getKoin().get<TorrentCleanupService>()
        val playback = getKoin().get<PlaybackService>()
        torrServer.startWithShutdownHook()
        cleanup.start()
        // VLC is a child process: a SIGTERM from outside the window (IDE stop, kill)
        // must take it down too, and the `finally` below is skipped on that path.
        Runtime.getRuntime().addShutdownHook(
            Thread({ playback.terminate() }, "kmovie-vlc-shutdown")
        )
        try {
            application {
                MainWindow(onCloseRequest = ::exitApplication)
            }
        } finally {
            playback.terminate()
            cleanup.stop()
            torrServer.shutdown()
            stopKoin()
        }
    }
}
