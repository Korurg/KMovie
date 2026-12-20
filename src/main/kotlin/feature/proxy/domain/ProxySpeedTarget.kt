package com.github.korurg.feature.proxy.domain

/**
 * Target of a proxy route speed check.
 *
 * Deliberately independent of the user's internet speed-test URL: that URL may point
 * to a Russian file chosen to measure the ISP, while a proxy check should use a neutral
 * foreign target and not send proxy traffic to Russian sites (or burn their IP there).
 */
internal object ProxySpeedTarget {
    const val URL = "https://speed.cloudflare.com/__down?bytes=50000000"
}
