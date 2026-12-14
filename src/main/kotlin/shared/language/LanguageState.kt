package com.github.korurg.shared.language

/**
 * The current UI language as a plain value.
 *
 * Non-composable code (TMDB requests, genre loading) needs the same language for the
 * API's `language` parameter, and a composition local is not readable from there.
 * The holder is kept in sync by `MainWindow` whenever the language changes.
 */
class LanguageState(initial: Language = Language.EN) {
    @Volatile
    var language: Language = initial
}
