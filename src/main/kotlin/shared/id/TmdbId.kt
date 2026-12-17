package com.github.korurg.shared.id

import kotlinx.serialization.Serializable

/**
 * TMDB's numeric id of a movie or a series.
 *
 * A value class so a TMDB id cannot be passed where a row id is expected: the number
 * itself carries no meaning. Jimmer entity properties stay `Long` (its KSP does not
 * support value-class properties yet), the conversion happens in the repository.
 */
@JvmInline
@Serializable
value class TmdbId(
    /** Value. */
    val value: Long,
) {
    companion object {
        fun of(value: Long): TmdbId = TmdbId(value)
    }
}
