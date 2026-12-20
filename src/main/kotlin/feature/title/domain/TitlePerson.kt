package com.github.korurg.feature.title.domain

/** One credited name of the card: actor and role, or director with no role. */
data class TitlePerson(
    /** Name. */
    val name: String,
    /** Role. */
    val role: String?,
)
