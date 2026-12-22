package com.github.korurg.feature.jackett.ui

import com.github.korurg.feature.jackett.domain.JackettConnectionState
import com.github.korurg.feature.jackett.domain.JackettConnectionUi
import com.github.korurg.feature.jackett.domain.JackettIndexerInfo
import com.github.korurg.feature.jackett.domain.JackettProxyChoice
import com.github.korurg.shared.i18n.MessageKey

/** Immutable state of the Jackett settings screen. */
data class JackettSettingsUiState(
    /** Connections in priority order. */
    val connections: List<JackettConnectionUi> = emptyList(),
    /** Usable proxies offered to Docker connections. */
    val proxyServers: List<JackettProxyChoice> = emptyList(),
    /** Container lifecycle state by connection id. */
    val states: Map<String, JackettConnectionState> = emptyMap(),
    /** Loaded indexers by connection id. */
    val indexersByConnection: Map<String, List<JackettIndexerInfo>> = emptyMap(),
    /** Connections whose indexers are loading now. */
    val loadingIndexers: Set<String> = emptySet(),
    /** Indexer load errors by connection id. */
    val indexerErrors: Map<String, String> = emptyMap(),
    /** Connection being dragged in the list, if any. */
    val draggedConnectionId: String? = null,
    /** User-visible error of the last save, if any. */
    val messageKey: MessageKey? = null,
)
