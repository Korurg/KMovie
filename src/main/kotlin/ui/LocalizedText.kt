package com.github.korurg.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import com.github.korurg.shared.language.Language
import io.github.oshai.kotlinlogging.KotlinLogging
import java.util.ResourceBundle

val LocalLanguage = compositionLocalOf { Language.EN }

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

private val logger = KotlinLogging.logger {}

@Composable
fun localizedText(key: String): String {
    val language = LocalLanguage.current
    val bundle = remember(language) {
        ResourceBundle.getBundle(
            "i18n.messages",
            java.util.Locale.forLanguageTag(language.localeTag),
            ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_DEFAULT)
        )
    }
    return if (bundle.containsKey(key)) {
        bundle.getString(key)
    } else {
        logger.warn { "Localized text for key=$key not found" }
        "{$key}"
    }
}
