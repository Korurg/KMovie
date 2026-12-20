package com.github.korurg.database

/** Keys and names used by the title tables. */
object TitleKeys {
    /** The only external source today; the column exists for the next one. */
    const val EXTERNAL_SOURCE_TMDB = "TMDB"

    /**
     * Merge key of a name: lower case, letters and digits only.
     *
     * `Dune: Part Two` and `Dune Part Two` must land on one title, while the year
     * stays a separate column because `Dune` (1984) and `Dune` (2021) differ.
     */
    fun nameKey(name: String): String = name.lowercase().filter { it.isLetterOrDigit() }
}
