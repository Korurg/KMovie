package com.github.korurg.feature.title.domain

/** Catalog seasons of the open title, enough to rebuild its series block offline. */
data class TitleCatalog(
    /** Seasons. */
    val seasons: List<Season> = emptyList(),
) {
    /** One catalog season. */
    data class Season(
        /** Season number. */
        val seasonNumber: Int,
        /** Name. */
        val name: String,
        /** Episode count. */
        val episodeCount: Int,
        /** Air year. */
        val airYear: Int?,
    )
}
