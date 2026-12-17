package com.github.korurg.feature.tmdb.domain

/** Health of the TMDB connection, shown in settings. */
sealed interface TmdbStatus {
    /** Never checked in this session. */
    data object Unknown : TmdbStatus

    data object Checking : TmdbStatus

    data object Ok : TmdbStatus

    /**
     * The network could not reach TMDB: DNS, timeout, TLS or a non-TMDB answer.
     * This is the "is it blocked" case the settings screen reports.
     */
    data class Unreachable(
        /** Detail message. */
        val detail: String?,
    ) : TmdbStatus

    /** TMDB answered and rejected the key. */
    data object Unauthorized : TmdbStatus
}
