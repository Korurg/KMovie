package com.github.korurg.ui.sidepanel

import androidx.compose.ui.graphics.vector.ImageVector

/** One navigation row of the main side panel. */
data class SidePanelNavItem(
    /** Stable key. */
    val key: String,
    /** Icon. */
    val icon: ImageVector,
    /** Label key. */
    val labelKey: String,
)
