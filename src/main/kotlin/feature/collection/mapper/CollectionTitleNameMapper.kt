package com.github.korurg.feature.collection.mapper

import com.github.korurg.database.domain.application.TitleTextRecord
import com.github.korurg.shared.language.Language

/** Picks the localized title name: current language, then fallback, then any stored one. */
internal fun collectionTitleName(
    translations: Map<Long, Map<Language, TitleTextRecord>>,
    titleId: Long,
    language: Language,
): String {
    val names = translations[titleId] ?: return ""
    val fallback = names.values.firstOrNull()?.name.orEmpty()
    return names[language]?.name ?: names[Language.FALLBACK]?.name ?: fallback
}
