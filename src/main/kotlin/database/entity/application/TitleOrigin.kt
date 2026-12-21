package com.github.korurg.database.entity.application

/**
 * How a title came into the library.
 *
 * It is not a checkbox on the title but its honest history: [TMDB] means the user
 * picked it from a TMDB suggestion, [RELEASE] means it was built from a Jackett
 * release before any metadata existed. Both are first-class: a title from a release
 * is shown without posters and overview until, and if, TMDB answers for it.
 */
enum class TitleOrigin {
    /** TMDB. */
    TMDB,

    /** Release. */
    RELEASE,
}
