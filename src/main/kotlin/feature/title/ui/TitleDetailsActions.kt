package com.github.korurg.feature.title.ui

import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleRelease
import com.github.korurg.shared.status.TitleStatus

/**
 * What the title card can do.
 *
 * As one object instead of eleven lambdas in the signature, so a parameter order
 * mistake stops being possible and the screen stays testable in isolation.
 */
data class TitleDetailsActions(
    /** Callback invoked on season selected. */
    val onSeasonSelected: (Int) -> Unit,
    /** Callback invoked on play episode. */
    val onPlayEpisode: (TitleEpisodeRow) -> Unit,
    /** Callback invoked on filter change. */
    val onFilterChange: (ReleaseFilters) -> Unit,
    /** Callback invoked on watch. */
    val onWatch: (TitleRelease) -> Unit,
    /** Continues the file the card was opened from, when it was opened from one. */
    val onResumeFile: () -> Unit,
    /** Callback invoked on back. */
    val onBack: () -> Unit,
    /** Callback invoked on refresh. */
    val onRefresh: () -> Unit,
    /** Callback invoked on notice dismiss. */
    val onNoticeDismiss: () -> Unit,
    /** Callback invoked when a collection status is chosen. */
    val onStatusSelected: (TitleStatus) -> Unit,
    /** Callback invoked when the favourite mark is toggled. */
    val onFavoriteToggle: () -> Unit,
)
