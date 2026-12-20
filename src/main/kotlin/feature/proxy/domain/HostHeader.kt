package com.github.korurg.feature.proxy.domain

/**
 * Value of the `Host` header for a URL.
 *
 * Ktor's URL builder exposes an unspecified port as `0`, so comparing it directly with
 * `443` produced `Host: host:0`, which Cloudflare rejects with 403. An unspecified port
 * must fall back to the scheme's default and, like the default port itself, be omitted.
 */
internal fun hostHeaderFor(protocolName: String, host: String, port: Int): String {
    val defaultPort = if (protocolName == "https") 443 else 80
    return if (port == 0 || port == defaultPort) host else "$host:$port"
}
