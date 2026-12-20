package com.github.korurg.feature.title.domain

/** Sort order of the release list, owned by the title screen. */
enum class TitleSort(
    /** Direction the UI starts with. */
    val defaultDescending: Boolean,
) {
    /** Recommended. */
    RECOMMENDED(true),

    /** Peers. */
    PEERS(true),

    /** Size. */
    SIZE(true),

    /** Quality. */
    QUALITY(true),
}
