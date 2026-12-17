package com.github.korurg.feature.episodes.domain

/** A labelled fact of the block. [labelKey] is an i18n key, not text. */
data class CardFact(
    val labelKey: String,
    /** Value. */
    val value: String,
)
