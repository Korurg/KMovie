package com.github.korurg.shared.language

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The current UI language, shared by the UI and non-composable services.
 *
 * Non-composable code (TMDB requests, genre loading) needs the same language for the
 * API's `language` parameter, and a composition local is not readable from there.
 * Seeded from the stored config in DI, so the very first composition already sees the
 * persisted language instead of the English default; [languageFlow] lets the screens
 * restart their language-bound effects when it changes at runtime.
 */
class LanguageState(initial: Language = Language.EN) {
    private val state = MutableStateFlow(initial)

    /** Emits the language on every change, for the UI to observe. */
    val languageFlow: StateFlow<Language> = state.asStateFlow()

    /** Current language for plain (non-composable) code. */
    var language: Language
        get() = state.value
        set(value) {
            state.value = value
        }
}
