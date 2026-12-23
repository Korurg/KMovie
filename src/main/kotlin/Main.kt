package com.github.korurg

import androidx.compose.ui.window.application
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppProfile
import com.github.korurg.configuration.model.LogLevel
import com.github.korurg.di.collectionWiringModule
import com.github.korurg.di.configurationModule
import com.github.korurg.di.coroutineModule
import com.github.korurg.di.databaseModule
import com.github.korurg.di.dockerModule
import com.github.korurg.di.httpClientModule
import com.github.korurg.di.libraryWiringModule
import com.github.korurg.di.loggingModule
import com.github.korurg.di.playbackWiringModule
import com.github.korurg.di.posterStoreModule
import com.github.korurg.di.shellModule
import com.github.korurg.di.torrentsWiringModule
import com.github.korurg.feature.audio.di.audioModule
import com.github.korurg.feature.collection.di.collectionModule
import com.github.korurg.feature.episodes.di.episodesModule
import com.github.korurg.feature.home.di.homeModule
import com.github.korurg.feature.jackett.JackettDockerService
import com.github.korurg.feature.jackett.di.jackettModule
import com.github.korurg.feature.library.di.libraryModule
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.di.playerModule
import com.github.korurg.feature.recommendation.di.recommendationModule
import com.github.korurg.feature.search.di.searchModule
import com.github.korurg.feature.settings.di.settingsModule
import com.github.korurg.feature.speedtest.di.speedTestModule
import com.github.korurg.feature.taste.di.tasteModule
import com.github.korurg.feature.title.di.titleModule
import com.github.korurg.feature.tmdb.TmdbGenreService
import com.github.korurg.feature.tmdb.di.tmdbModule
import com.github.korurg.feature.torrents.di.torrentsModule
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.TorrentCleanupService
import com.github.korurg.feature.torrserver.di.torrServerModule
import com.github.korurg.feature.update.UpdateService
import com.github.korurg.feature.update.client.BuildVersion
import com.github.korurg.feature.update.di.updateModule
import com.github.korurg.logging.LoggingService
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.ui.shell.MainWindow
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.runBlocking
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.Module
import org.koin.mp.KoinPlatform.getKoin
import kotlin.system.exitProcess

private val logger = KotlinLogging.logger {}

fun main(args: Array<String>) {
    val profile = resolveProfile(args)
    val configPath = ConfigurationService.defaultConfigPath(profile)
    val logging = LoggingService(LoggingService.logsDirFor(configPath))
    logging.configure(LogLevel.INFO)
    installUncaughtExceptionHandler()
    startKoin { modules(applicationModules(logging, profile)) }
    val configuration = getKoin().get<ConfigurationService>()
    logging.setLevel(configuration.appConfig.generalConfig.logLevel)
    logger.info { "app: starting profile=${profile.argument}" }
    val torrServer = getKoin().get<TorrServerService>()
    val jackettDocker = getKoin().get<JackettDockerService>()
    val cleanup = getKoin().get<TorrentCleanupService>()
    val playback = getKoin().get<PlaybackService>()
    val genres = getKoin().get<TmdbGenreService>()
    val updates = getKoin().get<UpdateService>()
    torrServer.startInBackground()
    jackettDocker.startInBackground()
    cleanup.start()
    genres.refreshInBackground()
    updates.startInBackground()
    Runtime.getRuntime().addShutdownHook(
        Thread({ stopPlaybackAndTorrServer(playback, torrServer, jackettDocker) }, "kmovie-shutdown"),
    )
    try {
        application {
            MainWindow(onCloseRequest = ::exitApplication)
        }
    } finally {
        stopServices(playback, torrServer, jackettDocker, cleanup, logging)
        updates.launchPendingRestart()
    }
}

private fun resolveProfile(args: Array<String>): AppProfile = try {
    AppProfile.select(args.toList(), releaseBuild = BuildVersion.current() != null)
} catch (error: IllegalArgumentException) {
    System.err.println("app: ${error.message}")
    exitProcess(1)
}

private fun applicationModules(logging: LoggingService, profile: AppProfile): List<Module> = listOf(
    loggingModule(logging),
    databaseModule(),
    configurationModule(profile),
    coroutineModule(),
    httpClientModule(),
    posterStoreModule(),
    dockerModule(),
    jackettModule(),
    torrServerModule(),
    audioModule(),
    playerModule(),
    playbackWiringModule(),
    tmdbModule(),
    titleModule(),
    episodesModule(),
    collectionModule(),
    collectionWiringModule(),
    searchModule(),
    recommendationModule(),
    speedTestModule(),
    tasteModule(),
    homeModule(),
    libraryModule(),
    libraryWiringModule(),
    torrentsModule(),
    torrentsWiringModule(),
    settingsModule(),
    updateModule(),
    shellModule(),
)

private fun installUncaughtExceptionHandler() {
    Thread.setDefaultUncaughtExceptionHandler { thread, error ->
        logger.error(error) { "app: uncaught exception in thread ${thread.name}" }
    }
}

private fun stopPlaybackAndTorrServer(
    playback: PlaybackService,
    torrServer: TorrServerService,
    jackettDocker: JackettDockerService,
) {
    runBlocking {
        runCatchingCancellable { playback.terminateAndSave() }
            .onFailure { logger.error(it) { "app: failed to stop playback" } }
        runCatchingCancellable { torrServer.shutdown() }
            .onFailure { logger.error(it) { "app: failed to stop TorrServer" } }
    }
    stopJackettContainers(jackettDocker)
}

private fun stopServices(
    playback: PlaybackService,
    torrServer: TorrServerService,
    jackettDocker: JackettDockerService,
    cleanup: TorrentCleanupService,
    logging: LoggingService,
) {
    stopPlaybackAndTorrServer(playback, torrServer, jackettDocker)
    cleanup.stop()
    stopKoin()
    logger.info { "app: stopped" }
    logging.stop()
}

private fun stopJackettContainers(jackettDocker: JackettDockerService) {
    runBlocking {
        runCatchingCancellable { jackettDocker.stopAll() }
            .onFailure { logger.error(it) { "app: failed to stop Jackett containers" } }
    }
}
