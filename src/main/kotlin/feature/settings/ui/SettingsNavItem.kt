package com.github.korurg.feature.settings.ui

import androidx.compose.ui.graphics.vector.ImageVector

/** One navigation row of the settings side panel. */
data class SettingsNavItem(
    /** Menu. */
    val menu: ActiveSettingsMenu,
    /** Icon. */
    val icon: ImageVector,
    /** Label key. */
    val labelKey: String,
)
