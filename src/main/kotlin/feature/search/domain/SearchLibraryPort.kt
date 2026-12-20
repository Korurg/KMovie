package com.github.korurg.feature.search.domain

import kotlinx.coroutines.flow.StateFlow

/** Library add progress exposed to the search result cards. */
interface SearchLibraryPort {
    /** Keys of results that are being added right now. */
    val inProgress: StateFlow<Set<String>>
}
