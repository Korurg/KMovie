package com.github.korurg.feature.audio.ui

import com.github.korurg.feature.audio.domain.AudioSettingsSort

/** User actions of the audio settings page. */
interface AudioSettingsActions {
    /** Filters the studio list. */
    fun onQueryChanged(query: String)

    /** Changes the list order. */
    fun onSortChanged(sort: AudioSettingsSort)

    /** Creates a studio by hand; returns whether the edit succeeded. */
    fun onStudioAdded(name: String): Boolean

    /** Renames a studio; returns whether the edit succeeded. */
    fun onStudioRenamed(studioId: Long, name: String): Boolean

    /** Changes the priority of a studio. */
    fun onRatingChanged(studioId: Long, rating: Int)

    /** Adds an alias to a studio; returns whether the edit succeeded. */
    fun onAliasAdded(studioId: Long, alias: String): Boolean

    /** Removes an alias from a studio; returns whether the edit succeeded. */
    fun onAliasRemoved(studioId: Long, normalizedKey: String): Boolean

    /** Deletes a studio with its aliases and preferences; returns whether the edit succeeded. */
    fun onStudioDeleted(studioId: Long): Boolean
}
