package com.github.korurg.unit.ui.shell

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.feature.collection.domain.CollectionTitleRef
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.domain.PlaybackAudioPromptEvent
import com.github.korurg.feature.playback.domain.PlaybackEvent
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.feature.update.UpdateService
import com.github.korurg.feature.update.domain.AppVersion
import com.github.korurg.feature.update.domain.DownloadProgress
import com.github.korurg.feature.update.domain.UpdateError
import com.github.korurg.feature.update.domain.UpdatePhase
import com.github.korurg.feature.update.domain.UpdateState
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.media.MediaType
import com.github.korurg.ui.shell.COLLECTION_KEY
import com.github.korurg.ui.shell.HOME_KEY
import com.github.korurg.ui.shell.Screen
import com.github.korurg.ui.shell.ShellStateHolder
import com.github.korurg.ui.shell.toTitleTarget
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Shell navigation keeps the title origin so the card opens over the screen that requested it. */
class ShellStateHolderTest {

    private val configuration = mock<ConfigurationService> {
        on { appConfig } doReturn AppConfig()
        on { config } doReturn MutableStateFlow(AppConfig())
    }
    private val torrServer = mock<TorrServerService> {
        on { state } doReturn MutableStateFlow<TorrServerState>(TorrServerState.Idle)
    }
    private val pendingAudioFlow = MutableStateFlow<AudioChoiceRequest?>(null)
    private val promptEvents = mutableListOf<PlaybackAudioPromptEvent>()
    private val playback = mock<PlaybackService> {
        on { events } doReturn MutableStateFlow<PlaybackEvent?>(null)
        on { pendingAudio } doReturn pendingAudioFlow
        on { onAudioPromptEvent(any()) } doAnswer { invocation ->
            promptEvents += invocation.getArgument<PlaybackAudioPromptEvent>(0)
            Unit
        }
    }
    private val updateState = MutableStateFlow(UpdateState())
    private val updates = mock<UpdateService> {
        on { state } doReturn updateState
    }
    private val holder = ShellStateHolder(
        configurationService = configuration,
        torrServerService = torrServer,
        playbackService = playback,
        updateService = updates,
        scope = CoroutineScope(testUnconfinedDispatcher()),
    )

    @Test
    fun `restart pending and current version from update service are published to the shell`() {
        assertFalse(holder.state.value.restartPending)
        assertEquals("dev", holder.state.value.currentVersion)

        updateState.value = UpdateState(
            currentVersion = checkNotNull(AppVersion.parse("1.2.3")),
            phase = UpdatePhase.RESTART_PENDING,
        )

        assertTrue(holder.state.value.restartPending)
        assertEquals("1.2.3", holder.state.value.currentVersion)
    }

    private fun version(text: String): AppVersion = checkNotNull(AppVersion.parse(text))

    private fun noticeHolder(service: UpdateService, delayMillis: Long): ShellStateHolder = ShellStateHolder(
        configuration,
        torrServer,
        playback,
        service,
        CoroutineScope(testUnconfinedDispatcher()),
    ).also { it.updateNoticeAutoHideMillis = delayMillis }

    @Test
    fun `available update notice is hidden until a newer version appears`() {
        val version2 = version("2.0.0")
        val version3 = version("3.0.0")
        updateState.value = UpdateState(phase = UpdatePhase.AVAILABLE, latestVersion = version2)
        assertEquals("2.0.0", holder.state.value.updateNotice?.version)
        holder.onUpdateNoticeDismissed()
        assertNull(holder.state.value.updateNotice)
        updateState.value = UpdateState(
            phase = UpdatePhase.DOWNLOADING,
            latestVersion = version2,
            progress = DownloadProgress(10, 100),
        )
        assertNull(holder.state.value.updateNotice)
        updateState.value = UpdateState(phase = UpdatePhase.AVAILABLE, latestVersion = version2)
        assertNull(holder.state.value.updateNotice)
        updateState.value = UpdateState(phase = UpdatePhase.AVAILABLE, latestVersion = version3)
        assertEquals("3.0.0", holder.state.value.updateNotice?.version)
        updateState.value = UpdateState(phase = UpdatePhase.RESTART_PENDING, latestVersion = version3)
        assertNull(holder.state.value.updateNotice)
    }

    @Test
    fun `auto hide pauses on hover and hides the version until launch`() {
        val version2 = version("2.0.0")
        val flow = MutableStateFlow(UpdateState())
        val service = mock<UpdateService> { on { state } doReturn flow }
        val noticeHolder = noticeHolder(service, delayMillis = 40)
        flow.value = UpdateState(phase = UpdatePhase.AVAILABLE, latestVersion = version2)
        assertEquals("2.0.0", noticeHolder.state.value.updateNotice?.version)
        noticeHolder.onUpdateNoticeHoverChanged(true)
        runBlocking { delay(100) }
        assertEquals("2.0.0", noticeHolder.state.value.updateNotice?.version)
        noticeHolder.onUpdateNoticeHoverChanged(false)
        runBlocking { withTimeout(1000) { noticeHolder.state.first { it.updateNotice == null } } }
        flow.value = UpdateState(phase = UpdatePhase.CHECKING)
        flow.value = UpdateState(phase = UpdatePhase.AVAILABLE, latestVersion = version2)
        assertNull(noticeHolder.state.value.updateNotice)
        flow.value = UpdateState(phase = UpdatePhase.AVAILABLE, latestVersion = version("3.0.0"))
        assertEquals("3.0.0", noticeHolder.state.value.updateNotice?.version)
    }

    @Test
    fun `update card shows progress and retryable errors and disables auto hide`() {
        val version2 = version("2.0.0")
        val flow = MutableStateFlow(UpdateState())
        var updateCalls = 0
        var retryCalls = 0
        val service = mock<UpdateService> {
            on { state } doReturn flow
            on { installAvailableUpdate() } doAnswer {
                updateCalls += 1
                Unit
            }
            on { retry() } doAnswer {
                retryCalls += 1
                Unit
            }
        }
        val noticeHolder = noticeHolder(service, delayMillis = 30)
        flow.value = UpdateState(phase = UpdatePhase.AVAILABLE, latestVersion = version2)
        noticeHolder.onUpdateRequested()
        assertEquals(1, updateCalls)
        runBlocking { delay(70) }
        assertEquals("2.0.0", noticeHolder.state.value.updateNotice?.version)

        val progress = DownloadProgress(50, 100)
        flow.value = UpdateState(phase = UpdatePhase.DOWNLOADING, latestVersion = version2, progress = progress)
        val downloading = noticeHolder.state.value.updateNotice
        assertNotNull(downloading)
        assertTrue(downloading.downloading)
        assertEquals(progress, downloading.progress)
        runBlocking { delay(70) }
        assertNotNull(noticeHolder.state.value.updateNotice)

        flow.value = UpdateState(
            phase = UpdatePhase.FAILED,
            latestVersion = version2,
            error = UpdateError.DOWNLOAD_FAILED,
        )
        assertEquals(MessageKey.UPDATE_DOWNLOAD_FAILED, noticeHolder.state.value.updateNotice?.errorMessageKey)
        assertTrue(noticeHolder.state.value.updateNotice?.canRetry == true)
        noticeHolder.onUpdateRetryRequested()
        assertEquals(1, retryCalls)
        flow.value = UpdateState(phase = UpdatePhase.FAILED, latestVersion = version2, error = UpdateError.NOT_WRITABLE)
        assertEquals(MessageKey.UPDATE_NOT_WRITABLE, noticeHolder.state.value.updateNotice?.errorMessageKey)
        assertFalse(noticeHolder.state.value.updateNotice?.canRetry ?: true)
    }

    @Test
    fun `title request keeps the current screen as its origin and closing clears it`() {
        val target = TitleOpenTarget.Tmdb(
            id = TmdbId.of(42),
            type = MediaType.TV,
            title = "Show",
        )
        holder.onNavigate(COLLECTION_KEY)
        assertEquals(Screen.COLLECTION, holder.state.value.currentScreen)

        holder.onTitleRequested(target)

        assertEquals(Screen.COLLECTION, holder.state.value.currentScreen)
        assertEquals(target, holder.state.value.titleTarget)
        assertEquals(Screen.COLLECTION, holder.state.value.titleOrigin)

        holder.onTitleClosed()
        assertNull(holder.state.value.titleTarget)
        assertNull(holder.state.value.titleOrigin)

        holder.onNavigate(HOME_KEY)
        holder.onTitleRequested(target)
        assertEquals(Screen.HOME, holder.state.value.titleOrigin)
    }

    @Test
    fun `clicking the selected screen on the side panel closes the open title card`() {
        val target = TitleOpenTarget.Tmdb(
            id = TmdbId.of(42),
            type = MediaType.TV,
            title = "Show",
        )
        holder.onTitleRequested(target)
        holder.onNavigate(HOME_KEY)

        assertEquals(Screen.HOME, holder.state.value.currentScreen)
        assertNull(holder.state.value.titleTarget)
        assertNull(holder.state.value.titleOrigin)

        holder.onNavigate(COLLECTION_KEY)
        holder.onTitleRequested(target)
        holder.onNavigate(COLLECTION_KEY)

        assertEquals(Screen.COLLECTION, holder.state.value.currentScreen)
        assertNull(holder.state.value.titleTarget)
        assertNull(holder.state.value.titleOrigin)

        holder.onTitleRequested(target)
        holder.onNavigate(HOME_KEY)
        assertNull(holder.state.value.titleTarget)
        assertNull(holder.state.value.titleOrigin)
    }

    @Test
    fun `post-start audio prompt is forwarded from playback and its actions reach playback`() {
        val option = AudioOption(
            studioId = 55,
            displayName = "LostFilm",
            rating = 3,
            audioTrackIndex = 0,
            matchedName = "LostFilm",
        )
        val request = AudioChoiceRequest(options = listOf(option), canRememberForSeason = true)

        pendingAudioFlow.value = request
        assertEquals(request, holder.state.value.pendingAudio)

        holder.onAudioPromptEvent(PlaybackAudioPromptEvent.Rated(option, 5))
        holder.onAudioPromptEvent(PlaybackAudioPromptEvent.Picked(option, rememberForSeason = true))
        holder.onAudioPromptEvent(PlaybackAudioPromptEvent.Dismissed)

        assertEquals(
            listOf(
                PlaybackAudioPromptEvent.Rated(option, 5),
                PlaybackAudioPromptEvent.Picked(option, rememberForSeason = true),
                PlaybackAudioPromptEvent.Dismissed,
            ),
            promptEvents,
        )

        pendingAudioFlow.value = null
        assertNull(holder.state.value.pendingAudio)
    }

    @Test
    fun `collection title ref maps to a tmdb or release target`() {
        assertEquals(
            TitleOpenTarget.Tmdb(
                id = TmdbId.of(42),
                type = MediaType.TV,
                title = "Show",
                releaseYear = 2024,
            ),
            CollectionTitleRef(tmdbId = 42, name = "Show", releaseYear = 2024, mediaType = MediaType.TV)
                .toTitleTarget(),
        )
        assertEquals(
            TitleOpenTarget.Release(name = "Film", originalName = null, year = 2010, type = MediaType.MOVIE),
            CollectionTitleRef(tmdbId = null, name = "Film", releaseYear = 2010, mediaType = MediaType.MOVIE)
                .toTitleTarget(),
        )
    }
}
