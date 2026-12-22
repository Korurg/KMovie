package com.github.korurg.database.domain.application

import com.github.korurg.shared.status.TitleStatus

/** Collection status and favourite mark of one title. */
data class TitleStatusRecord(
    /** Title identifier. */
    val titleId: Long,
    /** Section the title belongs to; `null` when only the favourite mark is set. */
    val status: TitleStatus?,
    /** Whether the title is marked as favourite. */
    val favorite: Boolean,
    /** Updated at. */
    val updatedAt: Long,
)
