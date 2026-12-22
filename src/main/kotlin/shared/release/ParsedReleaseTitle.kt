package com.github.korurg.shared.release

/** The parts of a release name that are not the title. */
data class ParsedReleaseTitle(
    /** Name. */
    val name: String?,
    /** Original name. */
    val originalName: String?,
    /** Year. */
    val year: Int?,
)
