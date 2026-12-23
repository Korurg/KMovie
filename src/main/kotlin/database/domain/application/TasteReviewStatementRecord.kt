package com.github.korurg.database.domain.application

/** One statement offered on a taste survey card. */
data class TasteReviewStatementRecord(
    /** Card slot from 1 to 5. */
    val slot: Int,
    /** Offered statement identifier. */
    val statementId: Long,
    /** Measured property identifier. */
    val propertyId: Long,
    /** Score change when selected. */
    val delta: Int,
    /** Statement text in the requested language. */
    val text: String,
    /** Whether the user selected the statement. */
    val selected: Boolean,
)
