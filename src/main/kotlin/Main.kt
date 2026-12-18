package com.github.korurg

import androidx.compose.ui.window.application
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.LogLevel
import com.github.korurg.di.configurationModule
import com.github.korurg.di.databaseModule
import com.github.korurg.di.httpClientModule
import com.github.korurg.di.loggingModule
import com.github.korurg.di.serializationModule
import com.github.korurg.feature.audio.di.audioModule
import com.github.korurg.feature.home.di.homeModule
import com.github.korurg.feature.jackett.JackettDockerService
import com.github.korurg.feature.jackett.di.jackettModule
import com.github.korurg.feature.library.di.libraryModule
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.di.playerModule
import com.github.korurg.feature.recommendation.di.recommendationModule
import com.github.korurg.feature.search.di.searchModule
import com.github.korurg.feature.speedtest.di.speedTestModule
import com.github.korurg.feature.title.di.titleModule
import com.github.korurg.feature.tmdb.TmdbGenreLoader
import com.github.korurg.feature.tmdb.di.tmdbModule
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.TorrentCleanupService
import com.github.korurg.feature.torrserver.di.torrServerModule
import com.github.korurg.logging.LoggingService
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.ui.MainWindow
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.runBlocking
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.mp.KoinPlatform.getKoin

private val logger = KotlinLogging.logger {}

fun main(args: Array<String>) {
    val logging = LoggingService(LoggingService.logsDirFor(ConfigurationService.defaultConfigPath()))
    logging.configure(LogLevel.INFO)
    installUncaughtExceptionHandler()
    startKoin {
        modules(
            loggingModule(logging),
            databaseModule(),
            configurationModule(),
            serializationModule(),
            httpClientModule(),
            jackettModule(),
            torrServerModule(),
            audioModule(),
            playerModule(),
            tmdbModule(),
            titleModule(),
            searchModule(),
            recommendationModule(),
            speedTestModule(),
            homeModule(),
            libraryModule(),
        )
    }
    val configuration = getKoin().get<ConfigurationService>()
    logging.setLevel(configuration.appConfig.generalConfig.logLevel)
    logger.info { "app: starting" }
    val torrServer = getKoin().get<TorrServerService>()
    val jackettDocker = getKoin().get<JackettDockerService>()
    val cleanup = getKoin().get<TorrentCleanupService>()
    val playback = getKoin().get<PlaybackService>()
    val genres = getKoin().get<TmdbGenreLoader>()
    torrServer.startWithShutdownHook()
    jackettDocker.startInBackground()
    cleanup.start()
    // Genres for the search screen; a configured key loads them on first start.
    genres.refreshInBackground()
    // VLC is a child process: a SIGTERM from outside the window (IDE stop, kill)
    // must take it down too, and the `finally` below is skipped on that path.
    Runtime.getRuntime().addShutdownHook(
        Thread({ playback.terminate() }, "kmovie-vlc-shutdown"),
    )
    Runtime.getRuntime().addShutdownHook(
        Thread({ stopJackettContainers(jackettDocker) }, "kmovie-jackett-shutdown"),
    )
    try {
        application {
            MainWindow(onCloseRequest = ::exitApplication)
        }
    } finally {
        playback.terminate()
        cleanup.stop()
        torrServer.shutdown()
        stopJackettContainers(jackettDocker)
        stopKoin()
        logger.info { "app: stopped" }
        logging.stop()
    }
}

private fun installUncaughtExceptionHandler() {
    Thread.setDefaultUncaughtExceptionHandler { thread, error ->
        logger.error(error) { "app: uncaught exception in thread ${thread.name}" }
    }
}

private fun stopJackettContainers(jackettDocker: JackettDockerService) {
    runBlocking {
        runCatchingCancellable { jackettDocker.stopAll() }
            .onFailure { logger.error(it) { "app: failed to stop Jackett containers" } }
    }
}
