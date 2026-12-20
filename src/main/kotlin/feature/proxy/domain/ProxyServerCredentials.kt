package com.github.korurg.feature.proxy.domain

/** The login a configured server expects, or `null` when it takes none. */
fun ProxyServerSpec.credentials(): ProxyCredentials? =
    username.takeIf { it.isNotBlank() }?.let { ProxyCredentials(it, password) }
