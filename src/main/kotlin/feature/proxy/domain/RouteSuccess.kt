package com.github.korurg.feature.proxy.domain

/** The route that answered, and the round trip it took. */
data class RouteSuccess(val route: Route, val millis: Long)
