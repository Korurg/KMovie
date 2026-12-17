package com.github.korurg.shared.language

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Languages the app is localized in.
 *
 * One enum for config values, TMDB requests, genre rows and title translations, so a
 * language is converted from a locale/API string once and compared as a value
 * afterwards. Storage uses [storageCode] (`ru`) and the UI bundle uses [localeTag].
 */
@Serializable
enum class Language(val storageCode: String, val localeTag: String) {
    /** English language. */
    @SerialName("en")
    EN("en", "en"),

    /** Russian language. */
    @SerialName("ru")
    RU("ru", "ru"),
    ;

    companion object {
        /** Primary language of the app; everything missing a translation falls back to it. */
        val FALLBACK: Language = EN

        /** Both supported languages: the genre catalog is loaded for all of them. */
        val ALL: List<Language> = entries

        fun of(value: String?): Language? {
            val code = value?.trim()?.lowercase()?.take(2) ?: return null
            return entries.firstOrNull { it.storageCode == code }
        }
    }
}
