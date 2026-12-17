package com.github.korurg.feature.proxy.domain

/**
 * Why a host never goes through a proxy, or the fact that it may.
 *
 * The reason is user-visible: the settings panel shows "local" next to an address instead
 * of a checkmark, so a silently ignored proxy setting is not mistaken for a broken one.
 */
sealed interface DirectRule {
    data object NotDirect : DirectRule

    /** A name that only resolves on this machine or network: loopback, `.local`. */
    data object LocalName : DirectRule

    /** A private IPv4 literal (`127.x`, `10.x`, `192.168.x`, ...). */
    data object LocalNetwork : DirectRule

    /** The user's exclusion list matched. [pattern] is the entry that did it. */
    data class Excluded(val pattern: String) : DirectRule

    /** Whether direct. */
    val isDirect: Boolean get() = this != NotDirect

    /** Localization key for the settings screen. */
    val messageKey: String
        get() = when (this) {
            NotDirect -> "proxyDirectNotDirect"
            LocalName -> "proxyDirectLocal"
            LocalNetwork -> "proxyDirectLocalNetwork"
            is Excluded -> "proxyDirectExcluded"
        }
}
