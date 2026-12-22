package com.github.korurg.database.domain.application

/** One episode row with the title it belongs to, for collection queries. */
data class TitleEpisodeRecord(
    /** Owning title identifier. */
    val titleId: Long,
    /** Episode row identifier. */
    val id: Long,
    /** Season number. */
    val seasonNumber: Int,
    /** Episode number, `null` for a whole-season row. */
    val episodeNumber: Int?,
    /** Last episode number for a range, when known. */
    val episodeEndNumber: Int?,
)
