package com.github.korurg.feature.title.domain

/** A labelled fact of the card. [labelKey] is an i18n key, not text. */
data class TitleFact(
    /** Label key. */
    val labelKey: String,
    /** Value. */
    val value: String,
)
