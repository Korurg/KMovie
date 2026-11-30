package com.github.korurg.ui.settings

/** One option of [SettingChoice]; [value] is what the caller stores. */
data class Choice<T>(val value: T, val title: String, val description: String = "")
