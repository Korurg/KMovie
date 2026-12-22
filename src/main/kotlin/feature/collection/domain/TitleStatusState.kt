package com.github.korurg.feature.collection.domain

import com.github.korurg.shared.status.TitleStatus

/** Collection status and favourite mark of a title, as the title card reads them. */
data class TitleStatusState(
    /** Section the title belongs to; `null` when no status is set. */
    val status: TitleStatus? = null,
    /** Whether the title is marked as favourite. */
    val favorite: Boolean = false,
)
