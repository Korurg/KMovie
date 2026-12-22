package com.github.korurg.unit.ui.shell

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.feature.collection.domain.CollectionTitleRef
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.domain.PlaybackEvent
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.feature.update.UpdateService
import com.github.korurg.feature.update.domain.AppVersion
import com.github.korurg.feature.update.domain.UpdatePhase
import com.github.korurg.feature.update.domain.UpdateState
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.media.MediaType
import com.github.korurg.ui.shell.COLLECTION_KEY
import com.github.korurg.ui.shell.HOME_KEY
import com.github.korurg.ui.shell.Screen
import com.github.korurg.ui.shell.ShellStateHolder
import com.github.korurg.ui.shell.toTitleTarget
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
    private val playback = mock<PlaybackService> {
        on { events } doReturn MutableStateFlow<PlaybackEvent?>(null)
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
