package com.github.korurg.feature.torrserver.ui

import com.github.korurg.feature.torrserver.domain.Draft

/** Callbacks of the TorrServer settings screen. */
data class TorrServerSettingsActions(
    /** Whether to manage the container. */
    val onManageContainerChanged: (Boolean) -> Unit,
    /** Any edited draft value. */
    val onDraftChanged: (Draft) -> Unit,
    /** Seeding switch. */
    val onSeedingChanged: (Boolean) -> Unit,
    /** Apply pending settings. */
    val onApply: () -> Unit,
    /** Dismiss the seeding warning. */
    val onWarningDismissed: () -> Unit,
    /** Confirm disabling seeding. */
    val onDisableSeeding: () -> Unit,
)
