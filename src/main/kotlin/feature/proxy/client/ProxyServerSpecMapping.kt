package com.github.korurg.feature.proxy.client

import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.proxy.domain.ProxyServerSpec

internal fun ProxyServer.toSpec(): ProxyServerSpec = ProxyServerSpec(
    id = id,
    label = label,
    type = type,
    host = host,
    port = port,
    username = username,
    password = password,
    enabled = enabled,
)
