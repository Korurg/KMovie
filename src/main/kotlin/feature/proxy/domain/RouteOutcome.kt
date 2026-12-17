package com.github.korurg.feature.proxy.domain

/**
 * What the transport observed about one host during one request.
 *
 * [attempted] holds every route OkHttp tried, in order; the last entry is the one that
 * answered when [answered] is not `null`. [answered] being `null` means the whole request
 * failed and nothing can be learned from the order except that it all went wrong.
 */
data class RouteOutcome(
    /** Host. */
    val host: String,
    val attempted: List<Route>,
    val answered: RouteSuccess?,
)
