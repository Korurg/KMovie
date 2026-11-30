package com.github.korurg.proxy

import com.github.korurg.configuration.data.ProxyServer

/** The login a configured server expects, or `null` when it takes none. */
fun ProxyServer.credentials(): ProxyCredentials? =
    username.takeIf { it.isNotBlank() }?.let { ProxyCredentials(it, password) }
