package com.github.korurg.configuration.model

/**
 * How an outbound request picks its route.
 *
 * The goal of the whole proxy feature is access, not anonymity: a service that answers
 * directly must be reached directly, so that latency and proxy bandwidth are not paid
 * for nothing. [AUTO] is therefore the default, and it learns per host which route
 * works instead of always going through a proxy first.
 */
enum class ProxyMode {
    /** Never touch a proxy; the configured servers are kept but unused. */
    DIRECT_ONLY,

    /**
     * Direct when it is known to work for this host, otherwise a proxy, with the other
     * option kept as a fallback inside the same request. Direct first while nothing is
     * known yet, because access through a proxy remains one hop away.
     */
    AUTO,

    /** A proxy first, direct only as a fallback: for a service that is blocked entirely. */
    PROXY_PREFERRED,
}
