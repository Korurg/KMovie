package com.github.korurg.unit.feature.update

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.update.UpdateService
import com.github.korurg.feature.update.client.GitHubReleaseClient
import com.github.korurg.feature.update.client.UpdateInstaller
import com.github.korurg.feature.update.client.UpdatePackageDownloader
import com.github.korurg.feature.update.domain.AppVersion
import com.github.korurg.feature.update.domain.AvailableRelease
import com.github.korurg.feature.update.domain.DownloadProgress
import com.github.korurg.feature.update.domain.UpdateError
import com.github.korurg.feature.update.domain.UpdatePhase
import com.github.korurg.feature.update.exception.UpdateChecksumException
import com.github.korurg.feature.update.exception.UpdateException
import com.github.korurg.shared.serialization.AppJson
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.CoroutineScope
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdateServiceTest {

    private val directory = Files.createTempDirectory("kmovie-update-service")
    private val configuration = ConfigurationService(AppJson.file, directory.resolve("config.json"))
    private val appDirectory = directory.resolve("app")
    private val devDownloadDirectory = directory.resolve("tmp").also { Files.createDirectories(it) }
    private val installedJar = appDirectory.resolve("kmovie-2.0.0.jar")
    private val downloadedPart = appDirectory.resolve("kmovie-2.0.0.jar.part")
    private val currentVersion = checkNotNull(AppVersion.parse("1.0.0"))
    private val newerVersion = checkNotNull(AppVersion.parse("2.0.0"))
    private val release = AvailableRelease(
        version = newerVersion,
        jarUrl = "https://example.test/kmovie-2.0.0.jar",
        checksumsUrl = "https://example.test/SHA256SUMS",
    )
    private val scope = CoroutineScope(testUnconfinedDispatcher())

    private var releaseCalls = 0
    private var downloadCalls = 0
    private var installCalls = 0
    private var launchCalls = 0

    private var latestReleaseProvider: suspend () -> AvailableRelease = { release }
    private var downloadProvider: suspend (AvailableRelease, Path, (DownloadProgress) -> Unit) -> Path =
        { _, _, _ -> downloadedPart }
    private var targetDirectoryProvider: Path? = appDirectory
    private var writable = true
    private var saveDownloadedProvider: (Path, AppVersion, Path) -> Path =
        { _, version, directory -> directory.resolve("kmovie-$version.jar") }
    private var installProvider: (Path, AppVersion) -> Path = { _, _ -> installedJar }
    private var launchProvider: (Path) -> Boolean = { true }

    private val releaseClient = mock<GitHubReleaseClient> {
        on { latestRelease() } doSuspendableAnswer {
            releaseCalls++
            latestReleaseProvider()
        }
    }

    private val downloader = mock<UpdatePackageDownloader> {
        on { download(any(), any(), any()) } doSuspendableAnswer { invocation ->
            downloadCalls++
            val progress = invocation.getArgument<(DownloadProgress) -> Unit>(2)
            downloadProvider(invocation.getArgument(0), invocation.getArgument(1), progress)
        }
    }

    private val installer = mock<UpdateInstaller> {
        on { devDownloadDirectory } doReturn devDownloadDirectory
        on { targetDirectory() } doAnswer { targetDirectoryProvider }
        on { isWritable() } doAnswer { writable }
        on { saveDownloaded(any(), any(), any()) } doAnswer { invocation ->
            saveDownloadedProvider(
                invocation.getArgument(0),
                invocation.getArgument(1),
                invocation.getArgument(2),
            )
        }
        on { install(any(), any()) } doAnswer { invocation ->
            installCalls++
            installProvider(invocation.getArgument(0), invocation.getArgument(1))
        }
        on { launch(any()) } doAnswer { invocation ->
            launchCalls++
            launchProvider(invocation.getArgument(0))
        }
    }

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    private fun service(version: AppVersion? = currentVersion): UpdateService =
        UpdateService(configuration, releaseClient, downloader, installer, scope, version)

    private fun setCheckOnStartup(enabled: Boolean) {
        val current = configuration.appConfig
        configuration.save(
            appConfig = current.copy(updateConfig = current.updateConfig.copy(checkOnStartup = enabled)),
        )
    }

    @Test
    fun `startup check honors the config flag and skips dev`() {
        setCheckOnStartup(false)
        val disabled = service()
        disabled.startInBackground()
        assertEquals(UpdatePhase.IDLE, disabled.state.value.phase)
        assertEquals(0, releaseCalls)

        val dev = service(version = null)
        dev.startInBackground()
        assertEquals(UpdatePhase.IDLE, dev.state.value.phase)
        assertEquals(0, releaseCalls)

        setCheckOnStartup(true)
        val enabled = service()
        enabled.startInBackground()
        assertEquals(UpdatePhase.AVAILABLE, enabled.state.value.phase)
        assertEquals(newerVersion, enabled.state.value.latestVersion)
        assertEquals(1, releaseCalls)
    }

    @Test
    fun `manual check in dev downloads the release to the temp directory`() {
        val dev = service(version = null)
        var downloadTarget: Path? = null
        var savedPart: Path? = null
        val part = devDownloadDirectory.resolve("kmovie-2.0.0.jar.part")
        downloadProvider = { releaseArg, targetDirectory, onProgress ->
            assertEquals(release, releaseArg)
            downloadTarget = targetDirectory
            onProgress(DownloadProgress(50, 100))
            assertEquals(UpdatePhase.DOWNLOADING, dev.state.value.phase)
            assertEquals(DownloadProgress(50, 100), dev.state.value.progress)
            part
        }
        saveDownloadedProvider = { downloadedPart, version, directory ->
            savedPart = downloadedPart
            assertEquals(newerVersion, version)
            assertEquals(devDownloadDirectory, directory)
            directory.resolve("kmovie-$version.jar")
        }

        dev.checkForUpdates()
        assertEquals(UpdatePhase.RELEASE_FOUND, dev.state.value.phase)
        assertEquals(newerVersion, dev.state.value.latestVersion)
        assertNull(dev.state.value.currentVersion)

        targetDirectoryProvider = null
        writable = false
        dev.installAvailableUpdate()

        assertEquals(devDownloadDirectory, downloadTarget)
        assertEquals(part, savedPart)
        assertEquals(UpdatePhase.DOWNLOADED, dev.state.value.phase)
        assertEquals(devDownloadDirectory.resolve("kmovie-2.0.0.jar"), dev.state.value.downloadedJar)
        assertEquals(1, downloadCalls)
        assertEquals(0, installCalls)
        assertNull(dev.state.value.progress)
        assertFalse(dev.launchPendingRestart())
        assertEquals(0, launchCalls)
    }

    @Test
    fun `updating downloads with progress and reaches restart pending`() {
        var installed: Pair<Path, AppVersion>? = null
        installProvider = { part, version ->
            installed = part to version
            installedJar
        }
        var update: UpdateService? = null
        downloadProvider = { releaseArg, targetDirectory, onProgress ->
            assertEquals(release, releaseArg)
            assertEquals(appDirectory, targetDirectory)
            onProgress(DownloadProgress(50, 100))
            assertEquals(UpdatePhase.DOWNLOADING, update?.state?.value?.phase)
            assertEquals(DownloadProgress(50, 100), update?.state?.value?.progress)
            update?.installAvailableUpdate()
            update?.checkForUpdates()
            downloadedPart
        }
        val created = service()
        update = created
        created.checkForUpdates()
        created.installAvailableUpdate()

        assertEquals(1, downloadCalls)
        assertEquals(1, installCalls)
        assertEquals(1, releaseCalls)
        assertEquals(downloadedPart to newerVersion, installed)
        assertEquals(UpdatePhase.RESTART_PENDING, created.state.value.phase)
        assertEquals(newerVersion, created.state.value.latestVersion)
        assertNull(created.state.value.progress)
        assertNull(created.state.value.error)
    }

    @Test
    fun `checking when current version is latest reports up to date`() {
        latestReleaseProvider = { release.copy(version = currentVersion) }
        val update = service()

        update.checkForUpdates()

        assertEquals(UpdatePhase.UP_TO_DATE, update.state.value.phase)
        assertEquals(currentVersion, update.state.value.latestVersion)
        assertEquals(0, downloadCalls)
    }

    @Test
    fun `a failed check maps to CHECK_FAILED and retry checks again`() {
        latestReleaseProvider = { throw UpdateException("offline") }
        val update = service()
        update.checkForUpdates()
        assertEquals(UpdatePhase.FAILED, update.state.value.phase)
        assertEquals(UpdateError.CHECK_FAILED, update.state.value.error)
        assertEquals(1, releaseCalls)

        latestReleaseProvider = { release }
        update.retry()

        assertEquals(UpdatePhase.AVAILABLE, update.state.value.phase)
        assertEquals(2, releaseCalls)
        assertNull(update.state.value.error)
    }

    @Test
    fun `installation preconditions fail before download and are not retried`() {
        writable = false
        val notWritable = service()
        notWritable.checkForUpdates()
        notWritable.installAvailableUpdate()
        assertEquals(UpdatePhase.FAILED, notWritable.state.value.phase)
        assertEquals(UpdateError.NOT_WRITABLE, notWritable.state.value.error)
        assertEquals(0, downloadCalls)
        notWritable.retry()
        assertEquals(UpdateError.NOT_WRITABLE, notWritable.state.value.error)
        assertEquals(0, downloadCalls)

        writable = true
        targetDirectoryProvider = null
        val unsupported = service()
        unsupported.checkForUpdates()
        unsupported.installAvailableUpdate()
        assertEquals(UpdatePhase.FAILED, unsupported.state.value.phase)
        assertEquals(UpdateError.NOT_SUPPORTED, unsupported.state.value.error)
        assertEquals(0, downloadCalls)
    }

    @Test
    fun `download failures are mapped and retry redownloads`() {
        downloadProvider = { _, _, _ -> throw UpdateException("network") }
        val network = service()
        network.checkForUpdates()
        network.installAvailableUpdate()
        assertEquals(UpdatePhase.FAILED, network.state.value.phase)
        assertEquals(UpdateError.DOWNLOAD_FAILED, network.state.value.error)
        assertEquals(1, downloadCalls)
        assertEquals(0, installCalls)

        downloadProvider = { _, _, _ -> throw UpdateChecksumException("mismatch") }
        val checksum = service()
        checksum.checkForUpdates()
        checksum.installAvailableUpdate()
        assertEquals(UpdatePhase.FAILED, checksum.state.value.phase)
        assertEquals(UpdateError.CHECKSUM_MISMATCH, checksum.state.value.error)
        assertEquals(2, downloadCalls)

        downloadProvider = { _, _, _ -> downloadedPart }
        checksum.retry()
        assertEquals(UpdatePhase.RESTART_PENDING, checksum.state.value.phase)
        assertEquals(3, downloadCalls)
        assertEquals(1, installCalls)
    }

    @Test
    fun `an install failure maps and retry redownloads and installs again`() {
        installProvider = { _, _ -> throw UpdateException("install") }
        val update = service()
        update.checkForUpdates()
        update.installAvailableUpdate()
        assertEquals(UpdatePhase.FAILED, update.state.value.phase)
        assertEquals(UpdateError.INSTALL_FAILED, update.state.value.error)
        assertEquals(1, downloadCalls)
        assertEquals(1, installCalls)

        installProvider = { _, _ -> installedJar }
        update.retry()

        assertEquals(UpdatePhase.RESTART_PENDING, update.state.value.phase)
        assertEquals(2, downloadCalls)
        assertEquals(2, installCalls)
    }

    @Test
    fun `restart pending launches once and ignores further checks`() {
        val update = service()
        update.checkForUpdates()
        update.installAvailableUpdate()
        var launched: Path? = null
        launchProvider = { jar ->
            launched = jar
            true
        }

        assertTrue(update.launchPendingRestart())
        assertEquals(installedJar, launched)
        assertEquals(1, launchCalls)
        assertFalse(update.launchPendingRestart())
        assertEquals(1, launchCalls)
        update.checkForUpdates()
        update.startInBackground()
        assertEquals(UpdatePhase.RESTART_PENDING, update.state.value.phase)
        assertEquals(1, releaseCalls)
    }
}
