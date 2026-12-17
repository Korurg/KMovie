package com.github.korurg.feature.recommendation.domain

/** Window size in dp, used to reject releases larger than the user can see. */
data class WindowSize(
    /** Width dp. */
    val widthDp: Int,
    /** Height dp. */
    val heightDp: Int,
)
