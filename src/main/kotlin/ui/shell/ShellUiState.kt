package com.github.korurg.ui.shell

import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.i18n.UiMessage
import com.github.korurg.shared.language.Language

/** Immutable global UI state of the window shell. */
data class ShellUiState(
    /** Active screen. */
    val currentScreen: Screen = Screen.HOME,
    /** Current UI language. */
    val language: Language = Language.EN,
    /** Current application version shown in About. */
    val currentVersion: String = "dev",
    /** Whether TorrServer is running. */
    val torrServerRunning: Boolean = false,
    /** Title card currently open, if any. */
    val titleTarget: TitleOpenTarget? = null,
    /** Screen the open title card belongs to. */
    val titleOrigin: Screen? = null,
    /** Selected page of the settings section. */
    val activeSettingsMenu: ActiveSettingsMenu = ActiveSettingsMenu.GENERAL,
    /** Pending user-facing notices. */
    val notices: List<UiMessage> = emptyList(),
    /** Update notification shown in the bottom-right corner, if any. */
    val updateNotice: UpdateNoticeUiState? = null,
    /** Post-start dubbing prompt waiting over the current screen, if any. */
    val pendingAudio: AudioChoiceRequest? = null,
    /** Whether the app should close to restart into an installed JAR. */
    val restartPending: Boolean = false,
)
