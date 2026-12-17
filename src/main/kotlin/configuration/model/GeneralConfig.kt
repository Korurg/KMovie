package com.github.korurg.configuration.model

import com.github.korurg.shared.language.Language
import kotlinx.serialization.Serializable

/**
 * General preferences that are not tied to an integration.
 *
 * [language] is the UI language and also the language TMDB and the genre catalog are
 * asked for, so it is stored with the rest of the config and survives a restart.
 * [logLevel] is the minimum level written to the log files; it can be changed while the
 * app is running.
 */
@Serializable
data class GeneralConfig(val language: Language = Language.EN, val logLevel: LogLevel = LogLevel.INFO)
