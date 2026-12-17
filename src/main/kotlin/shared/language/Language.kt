package com.github.korurg.shared.language

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Languages the app is localized in.
 *
 * One enum for config values, TMDB requests, genre rows and title translations, so a
 * language is converted from a locale/API string once and compared as a value
 * afterwards. Storage uses [storageCode] (`ru`), TMDB uses [tmdbCode] (`ru-RU`) and
 * the UI bundle uses [localeTag].
 */
@Serializable
enum class Language(val storageCode: String, private val tmdbCode: String, val localeTag: String) {
    @SerialName("en")
    EN("en", "en-US", "en"),

    @SerialName("ru")
    RU("ru", "ru-RU", "ru"),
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
