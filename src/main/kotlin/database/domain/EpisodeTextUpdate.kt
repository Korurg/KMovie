package com.github.korurg.database.domain

import com.github.korurg.shared.language.Language

/** One language's localized text for an episode. */
data class EpisodeTextUpdate(
    /** Episode ID. */
    val episodeId: Long,
    /** Language. */
    val language: Language,
    /** Name. */
    val name: String?,
    /** Overview text. */
    val overview: String?,
    /** Air date. */
    val airDate: String?,
    /** Runtime minutes. */
    val runtimeMinutes: Int?,
    /** Still path. */
    val stillPath: String? = null,
)
