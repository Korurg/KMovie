package com.github.korurg.unit.feature.update.ui

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.update.UpdateService
import com.github.korurg.feature.update.domain.AppVersion
import com.github.korurg.feature.update.domain.DownloadProgress
import com.github.korurg.feature.update.domain.UpdateError
import com.github.korurg.feature.update.domain.UpdatePhase
import com.github.korurg.feature.update.domain.UpdateState
import com.github.korurg.feature.update.ui.UpdatesSettingsStateHolder
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.serialization.AppJson
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdatesSettingsStateHolderTest {

    private val directory = Files.createTempDirectory("kmovie-updates-settings")
    private val configuration = ConfigurationService(AppJson.file, directory.resolve("config.json"))
    private val currentVersion = checkNotNull(AppVersion.parse("1.0.0"))
    private val newerVersion = checkNotNull(AppVersion.parse("2.0.0"))
    private val updateState = MutableStateFlow(UpdateState(currentVersion = currentVersion))
    private var checkCalls = 0
    private var updateCalls = 0
    private var retryCalls = 0
    private val service = mock<UpdateService> {
        on { state } doReturn updateState
        on { checkForUpdates() } doAnswer {
            checkCalls += 1
            Unit
        }
        on { installAvailableUpdate() } doAnswer {
            updateCalls += 1
            Unit
        }
        on { retry() } doAnswer {
            retryCalls += 1
            Unit
        }
    }
    private val holder = UpdatesSettingsStateHolder(
        updateService = service,
        configurationService = configuration,
        scope = CoroutineScope(testUnconfinedDispatcher()),
    )

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `startup switch saves config and buttons call the service`() {
        updateState.value = UpdateState(
            currentVersion = currentVersion,
            phase = UpdatePhase.AVAILABLE,
            latestVersion = newerVersion,
        )
        assertTrue(holder.state.value.checkOnStartup)
        holder.onCheckOnStartupChanged(false)
        assertFalse(configuration.appConfig.updateConfig.checkOnStartup)
        assertFalse(holder.state.value.checkOnStartup)
        assertEquals(UpdatePhase.AVAILABLE, holder.state.value.phase)
        assertEquals(0, checkCalls)
        holder.onCheckForUpdates()
        holder.onUpdate()
        holder.onRetry()
        assertEquals(1, checkCalls)
        assertEquals(1, updateCalls)
        assertEquals(1, retryCalls)
    }

    @Test
    fun `update state maps versions progress and retryable errors`() {
        updateState.value = UpdateState(
            currentVersion = null,
            phase = UpdatePhase.RELEASE_FOUND,
            latestVersion = newerVersion,
        )
        assertEquals("dev", holder.state.value.currentVersion)
        assertEquals("2.0.0", holder.state.value.latestVersion)
        assertEquals(UpdatePhase.RELEASE_FOUND, holder.state.value.phase)
        assertNull(holder.state.value.errorMessageKey)
        assertFalse(holder.state.value.canRetry)
        val savedJar = directory.resolve("kmovie-2.0.0.jar")
        updateState.value = UpdateState(
            currentVersion = null,
            phase = UpdatePhase.DOWNLOADED,
            latestVersion = newerVersion,
            downloadedJar = savedJar,
        )
        assertEquals(UpdatePhase.DOWNLOADED, holder.state.value.phase)
        assertEquals(savedJar.toString(), holder.state.value.downloadedPath)
        val progress = DownloadProgress(downloadedBytes = 50, totalBytes = 100)
        updateState.value = UpdateState(
            currentVersion = currentVersion,
            phase = UpdatePhase.DOWNLOADING,
            latestVersion = newerVersion,
            progress = progress,
        )
        assertEquals("1.0.0", holder.state.value.currentVersion)
        assertEquals(progress, holder.state.value.progress)
        val errors = listOf(
            Triple(UpdateError.CHECK_FAILED, MessageKey.UPDATE_CHECK_FAILED, true),
            Triple(UpdateError.DOWNLOAD_FAILED, MessageKey.UPDATE_DOWNLOAD_FAILED, true),
            Triple(UpdateError.CHECKSUM_MISMATCH, MessageKey.UPDATE_CHECKSUM_MISMATCH, true),
            Triple(UpdateError.INSTALL_FAILED, MessageKey.UPDATE_INSTALL_FAILED, true),
            Triple(UpdateError.NOT_SUPPORTED, MessageKey.UPDATE_NOT_SUPPORTED, false),
            Triple(UpdateError.NOT_WRITABLE, MessageKey.UPDATE_NOT_WRITABLE, false),
        )
        errors.forEach { (error, messageKey, canRetry) ->
            updateState.value = UpdateState(
                currentVersion = currentVersion,
                phase = UpdatePhase.FAILED,
                latestVersion = newerVersion,
                error = error,
            )
            assertEquals(messageKey, holder.state.value.errorMessageKey)
            assertEquals(canRetry, holder.state.value.canRetry)
        }
    }
}
