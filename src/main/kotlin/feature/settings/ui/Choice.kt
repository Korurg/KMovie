package com.github.korurg.feature.settings.ui

/** One option of [SettingChoice]; [value] is what the caller stores. */
data class Choice<T>(
    val value: T,
    /** Title. */
    val title: String,
    /** Description. */
    val description: String = "",
)
