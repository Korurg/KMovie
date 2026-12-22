package com.github.korurg.feature.title

import com.github.korurg.feature.collection.CollectionStatusService
import com.github.korurg.feature.collection.domain.TitleStatusState
import com.github.korurg.shared.status.TitleStatus

/** Collection status of a title as the title card reads and changes it. */
class TitleStatusService(private val collection: CollectionStatusService) {

    /** Current status and favourite mark of [titleId]. */
    suspend fun stateOf(titleId: Long): TitleStatusState = collection.stateOf(titleId)

    /** Saves [status] of [titleId]; `false` when the write failed. */
    suspend fun setStatus(titleId: Long, status: TitleStatus): Boolean = collection.setStatus(titleId, status) != null

    /** Saves the favourite mark of [titleId]; `false` when the write failed. */
    suspend fun setFavorite(titleId: Long, favorite: Boolean): Boolean =
        collection.setFavorite(titleId, favorite) != null
}
