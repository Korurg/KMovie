package com.github.korurg.feature.title.domain

/** What a title is called when searching Jackett for it. */
data class TitleReleaseQuery(
    /** Query. */
    val query: String,
    /** Year. */
    val year: Int?,
) {
    /** Text. */
    val text: String get() = listOfNotNull(query, year?.toString()).joinToString(" ")
}
