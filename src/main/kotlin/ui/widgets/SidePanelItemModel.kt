package com.github.korurg.ui.widgets

import androidx.compose.ui.graphics.vector.ImageVector

/** Icon and label of one side panel item. */
data class SidePanelItemModel(
    /** Image vector. */
    val imageVector: ImageVector,
    /** Content description. */
    val contentDescription: String,
)
