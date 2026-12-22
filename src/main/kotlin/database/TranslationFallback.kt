package com.github.korurg.database

import com.github.korurg.shared.language.Language

/** Picks [language] from stored translations, falling back to [Language.FALLBACK] when absent. */
internal fun <T> pickTranslation(translations: Map<Language, T>, language: Language): T? =
    translations[language] ?: translations[Language.FALLBACK]
