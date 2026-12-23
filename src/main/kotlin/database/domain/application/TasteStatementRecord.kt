package com.github.korurg.database.domain.application

import com.github.korurg.shared.media.MediaType

/** A survey statement with localized text and genre applicability. */
data class TasteStatementRecord(
    /** Statement identifier. */
    val statementId: Long,
    /** Measured property identifier. */
    val propertyId: Long,
    /** Score change when selected. */
    val delta: Int,
    /** Text in the requested language. */
    val text: String,
    /** Genre limits by media type; empty means common for every title. */
    val genres: Map<MediaType, Set<Int>>,
)
