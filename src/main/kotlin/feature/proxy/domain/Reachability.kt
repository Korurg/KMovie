package com.github.korurg.feature.proxy.domain

/** How a check of one address went. */
sealed interface Reachability {
    /**
     * The address answered. [millis] is the round trip of the check; it is 0 for a loopback
     * proxy because a local connect really takes under a millisecond, and that is reported
     * as "local" rather than hidden behind a rounded number.
     */
    data class Reachable(val millis: Long) : Reachability

    /** The address did not answer; [detail] is a masked transport message. */
    data class Unreachable(val detail: String?) : Reachability

    /** The check was not run: a disabled integration, a blank URL. */
    data object NotConfigured : Reachability

    /** Whether reachable. */
    val isReachable: Boolean get() = this is Reachable
}
