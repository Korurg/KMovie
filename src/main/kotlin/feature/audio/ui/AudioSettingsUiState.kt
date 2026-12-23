package com.github.korurg.feature.audio.ui

import com.github.korurg.feature.audio.domain.AudioSettingsSort
import com.github.korurg.shared.i18n.MessageKey

/** Immutable state of the audio settings page. */
data class AudioSettingsUiState(
    /** Studios matching [query], in [sort] order. */
    val studios: List<AudioStudioSettingsItem> = emptyList(),
    /** Search text over studio names and aliases. */
    val query: String = "",
    /** Current list order. */
    val sort: AudioSettingsSort = AudioSettingsSort.RATING,
    /** User-visible error of the last edit, if any. */
    val messageKey: MessageKey? = null,
    /** Studio the last error belongs to, or `null` for a page-wide error such as adding a studio. */
    val messageStudioId: Long? = null,
)
