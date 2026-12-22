package com.github.korurg.shared.release

/** Sort order of a release list; [defaultDescending] is what the UI starts with. */
enum class ReleaseSort(val defaultDescending: Boolean) {
    /** Recommended. */
    RECOMMENDED(true),

    /** Peers. */
    PEERS(true),

    /** Size. */
    SIZE(true),

    /** Quality. */
    QUALITY(true),
}
