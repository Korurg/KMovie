package com.github.korurg.feature.torrents.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** Optional icon and tone of a counter tile. */
data class StatTileStyle(
    /** Icon. */
    val icon: ImageVector? = null,
    /** Tint. */
    val tint: Color? = null,
    /** Whether warning. */
    val isWarning: Boolean = false,
)
