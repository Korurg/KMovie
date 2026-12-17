package com.github.korurg.feature.proxy

import com.github.korurg.configuration.model.ProxyServer

/** The login a configured server expects, or `null` when it takes none. */
fun ProxyServer.credentials(): ProxyCredentials? =
    username.takeIf { it.isNotBlank() }?.let { ProxyCredentials(it, password) }
