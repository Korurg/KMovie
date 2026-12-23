package com.github.korurg.feature.update

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.update.client.BuildVersion
import com.github.korurg.feature.update.client.GitHubReleaseClient
import com.github.korurg.feature.update.client.UpdateInstaller
import com.github.korurg.feature.update.client.UpdatePackageDownloader
import com.github.korurg.feature.update.domain.AppVersion
import com.github.korurg.feature.update.domain.AvailableRelease
import com.github.korurg.feature.update.domain.DownloadProgress
import com.github.korurg.feature.update.domain.UpdateError
import com.github.korurg.feature.update.domain.UpdatePhase
import com.github.korurg.feature.update.domain.UpdateState
import com.github.korurg.feature.update.exception.UpdateChecksumException
import com.github.korurg.feature.update.exception.UpdateException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.nio.file.Path

private val logger = KotlinLogging.logger {}

/**
 * Checks, downloads and installs stable releases of the application.
 *
 * Only one check or download runs at a time. After a successful install the state is
 * [UpdatePhase.RESTART_PENDING]; [launchPendingRestart] is called by the composition
 * root after the window and services are stopped. Dev builds have no JAR to install next
 * to, so they download the verified release into the installer's dev directory and stop
 * at [UpdatePhase.DOWNLOADED].
 */
class UpdateService(
    private val configuration: ConfigurationService,
    private val releaseClient: GitHubReleaseClient,
    private val downloader: UpdatePackageDownloader,
    private val installer: UpdateInstaller,
    private val scope: CoroutineScope,
    private val currentVersion: AppVersion? = BuildVersion.current()?.let(AppVersion::parse),
) {
    private val _state = MutableStateFlow(UpdateState(currentVersion = currentVersion))

    /** Current update lifecycle state. */
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val operationLock = Any()
    private var operationJob: Job? = null

    @Volatile
    private var pendingRelease: AvailableRelease? = null

    @Volatile
    private var pendingRestartJar: Path? = null

    /** Runs the startup check only in a release JAR and when enabled in the config. */
    fun startInBackground() {
        if (currentVersion == null) return
        if (!configuration.appConfig.updateConfig.checkOnStartup) return
        startOperation { runCheck() }
    }

    /** Manually checks GitHub; in dev only reports the latest stable release. */
    fun checkForUpdates() {
        startOperation { runCheck() }
    }

    /** Downloads and installs the release found by the last successful check. */
    fun installAvailableUpdate() {
        val release = pendingRelease ?: return
        startOperation(
            canStart = {
                val phase = _state.value.phase
                phase == UpdatePhase.AVAILABLE || phase == UpdatePhase.RELEASE_FOUND
            },
        ) {
            runDownloadAndInstall(release)
        }
    }

    /** Retries the failed step for retryable failures. */
    fun retry() {
        val current = _state.value
        val error = current.error ?: return
        if (current.phase != UpdatePhase.FAILED || !error.retryable) return
        if (error == UpdateError.CHECK_FAILED) {
            startOperation { runCheck() }
            return
        }
        val release = pendingRelease
        if (release == null) {
            startOperation { runCheck() }
        } else {
            startOperation(canStart = { _state.value.phase == UpdatePhase.FAILED }) {
                runDownloadAndInstall(release)
            }
        }
    }

    /** Starts the installed JAR once, after the window and services have stopped. */
    @Synchronized
    fun launchPendingRestart(): Boolean {
        val jar = pendingRestartJar ?: return false
        pendingRestartJar = null
        return installer.launch(jar)
    }

    private fun startOperation(canStart: () -> Boolean = { true }, block: suspend () -> Unit) {
        synchronized(operationLock) {
            if (operationJob?.isActive == true) return
            if (_state.value.phase == UpdatePhase.RESTART_PENDING) return
            if (!canStart()) return
            val job = scope.launch(start = CoroutineStart.LAZY) { block() }
            operationJob = job
            job.start()
        }
    }

    private suspend fun runCheck() {
        pendingRelease = null
        publish(UpdatePhase.CHECKING)
        runCatchingCancellable { releaseClient.latestRelease() }
            .onSuccess { release ->
                val current = currentVersion
                when {
                    current == null -> {
                        pendingRelease = release
                        publish(UpdatePhase.RELEASE_FOUND, release)
                    }

                    release.version > current -> {
                        pendingRelease = release
                        publish(UpdatePhase.AVAILABLE, release)
                    }

                    else -> {
                        pendingRelease = null
                        publish(UpdatePhase.UP_TO_DATE, release)
                    }
                }
            }
            .onFailure { error ->
                if (error !is UpdateException) {
                    logger.error(error) { "update: check failed unexpectedly" }
                }
                publish(UpdatePhase.FAILED, error = UpdateError.CHECK_FAILED)
            }
    }

    private suspend fun runDownloadAndInstall(release: AvailableRelease) {
        if (currentVersion == null) {
            runDevDownload(release)
            return
        }
        val targetDirectory = installer.targetDirectory()
        if (targetDirectory == null) {
            logger.warn { "update: installation is only available from a JAR" }
            publish(UpdatePhase.FAILED, error = UpdateError.NOT_SUPPORTED)
            return
        }
        if (!installer.isWritable()) {
            logger.warn { "update: directory of the running JAR is not writable" }
            publish(UpdatePhase.FAILED, error = UpdateError.NOT_WRITABLE)
            return
        }
        val part = downloadUpdate(release, targetDirectory) ?: return
        val installed = runCatchingCancellable { installer.install(part, release.version) }.getOrElse { error ->
            if (error !is UpdateException) {
                logger.error(error) { "update: install failed unexpectedly" }
            }
            publish(UpdatePhase.FAILED, error = UpdateError.INSTALL_FAILED)
            return
        }
        pendingRestartJar = installed
        publish(UpdatePhase.RESTART_PENDING, release)
    }

    private suspend fun runDevDownload(release: AvailableRelease) {
        val directory = installer.devDownloadDirectory
        val part = downloadUpdate(release, directory) ?: return
        val saved = runCatchingCancellable {
            installer.saveDownloaded(part, release.version, directory)
        }.getOrElse { error ->
            if (error !is UpdateException) {
                logger.error(error) { "update: saving dev download failed unexpectedly" }
            }
            publish(UpdatePhase.FAILED, error = UpdateError.INSTALL_FAILED)
            return
        }
        logger.info { "update: downloaded ${release.version} to $saved" }
        publish(UpdatePhase.DOWNLOADED, release, downloadedJar = saved)
    }

    private suspend fun downloadUpdate(release: AvailableRelease, targetDirectory: Path): Path? {
        publish(UpdatePhase.DOWNLOADING, release)
        return runCatchingCancellable {
            downloader.download(release, targetDirectory) { progress: DownloadProgress ->
                _state.update { state -> state.copy(progress = progress) }
            }
        }.getOrElse { error ->
            val mapped = if (error is UpdateChecksumException) {
                UpdateError.CHECKSUM_MISMATCH
            } else {
                if (error !is UpdateException) logger.error(error) { "update: download failed unexpectedly" }
                UpdateError.DOWNLOAD_FAILED
            }
            publish(UpdatePhase.FAILED, error = mapped)
            null
        }
    }

    private fun publish(
        phase: UpdatePhase,
        release: AvailableRelease? = null,
        error: UpdateError? = null,
        downloadedJar: Path? = null,
    ) {
        _state.update { current ->
            current.copy(
                phase = phase,
                latestVersion = release?.version ?: current.latestVersion,
                progress = null,
                error = error,
                downloadedJar = downloadedJar,
            )
        }
    }
}
