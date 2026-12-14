package com.github.korurg.feature.settings.ui

/** One option of [SettingChoice]; [value] is what the caller stores. */
data class Choice<T>(val value: T, val title: String, val description: String = "")
