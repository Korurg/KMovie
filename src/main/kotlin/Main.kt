package com.github.korurg

import androidx.compose.ui.window.application
import com.github.korurg.di.*
import com.github.korurg.torrserver.TorrentCleanupService
import com.github.korurg.torrserver.TorrServerService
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
                torrServerModule()
            )
        }
        val torrServer = getKoin().get<TorrServerService>()
        val cleanup = getKoin().get<TorrentCleanupService>()
        torrServer.startWithShutdownHook()
        cleanup.start()
        try {
            application {
                MainWindow(onCloseRequest = ::exitApplication)
            }
        } finally {
            cleanup.stop()
            torrServer.shutdown()
            stopKoin()
        }
    }
}
