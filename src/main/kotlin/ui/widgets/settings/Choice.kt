package com.github.korurg.ui.widgets.settings

/** One option of [SettingChoice]; [value] is what the caller stores. */
data class Choice<T>(
    val value: T,
    /** Title. */
    val title: String,
    /** Description. */
    val description: String = "",
)
