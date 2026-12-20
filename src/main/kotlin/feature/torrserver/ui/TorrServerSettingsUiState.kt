package com.github.korurg.feature.torrserver.ui

import com.github.korurg.feature.torrserver.domain.Draft
import com.github.korurg.feature.torrserver.domain.ParsedDraft
import com.github.korurg.feature.torrserver.domain.TorrServerSettingsData
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.shared.i18n.MessageKey

/** Immutable UI state of the TorrServer settings screen. */
data class TorrServerSettingsUiState(
    /** Editable form draft. */
    val draft: Draft = Draft.default(),
    /** Per-field validity and assembled settings for [draft]. */
    val parsed: ParsedDraft = ParsedDraft.of(Draft.default(), TorrServerSettingsData()),
    /** Whether there are valid changes to apply. */
    val pending: Boolean = false,
    /** Whether applying needs a container recreation. */
    val pendingContainer: Boolean = false,
    /** Whether applying can be done live over REST. */
    val pendingLive: Boolean = false,
    /** Absolute cache path shown under the draft field. */
    val resolvedCachePath: String = "",
    /** Absolute config path shown under the draft field. */
    val resolvedConfigPath: String = "",
    /** Whether the seeding warning dialog is open. */
    val warningOpen: Boolean = false,
    /** Result message of the last apply action. */
    val messageKey: MessageKey? = null,
    /** Optional detail appended to [messageKey]. */
    val messageDetail: String? = null,
    /** Whether an apply operation is running. */
    val applying: Boolean = false,
    /** Current TorrServer lifecycle state. */
    val serverState: TorrServerState = TorrServerState.Idle,
)
