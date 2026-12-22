package com.github.korurg.feature.title.domain

import com.github.korurg.feature.collection.domain.TitleStatusState
import com.github.korurg.shared.status.TitleStatus

/** Collection status and favourite marks of a title, a port to the collection feature. */
interface TitleCollectionPort {
    /** Current status and favourite mark of [titleId]; empty when nothing is stored. */
    suspend fun stateOf(titleId: Long): TitleStatusState

    /** Sets [status] of [titleId], keeping its favourite mark; `null` when the write failed. */
    suspend fun setStatus(titleId: Long, status: TitleStatus): TitleStatusState?

    /** Sets or clears the favourite mark of [titleId], keeping its status; `null` when the write failed. */
    suspend fun setFavorite(titleId: Long, favorite: Boolean): TitleStatusState?
}
