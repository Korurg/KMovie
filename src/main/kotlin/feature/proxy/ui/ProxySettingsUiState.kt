package com.github.korurg.feature.proxy.ui

import com.github.korurg.feature.proxy.domain.AddressHealth
import com.github.korurg.feature.proxy.domain.HostPreference
import com.github.korurg.feature.proxy.domain.ProxyModeOption
import com.github.korurg.feature.proxy.domain.ProxyServerUi
import com.github.korurg.shared.i18n.MessageKey

/** Immutable state of the proxy settings screen. */
data class ProxySettingsUiState(
    /** Selected routing mode. */
    val mode: ProxyModeOption = ProxyModeOption.DIRECT_ONLY,
    /** Configured servers in priority order. */
    val servers: List<ProxyServerUi> = emptyList(),
    /** Exclusion patterns, one per line. */
    val exclusions: String = "",
    /** Last address availability rows. */
    val availability: List<AddressHealth> = emptyList(),
    /** Whether the availability check is running. */
    val checking: Boolean = false,
    /** Whether the availability check ran at least once. */
    val checkedOnce: Boolean = false,
    /** Learned routes. */
    val learned: List<HostPreference> = emptyList(),
    /** Pending and finished checks per server id. */
    val checks: Map<String, ProxyServerCheckUiState> = emptyMap(),
    /** User-visible error of the last save, if any. */
    val messageKey: MessageKey? = null,
)
