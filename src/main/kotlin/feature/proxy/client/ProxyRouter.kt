package com.github.korurg.feature.proxy.client

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.ProxyConfig
import com.github.korurg.feature.proxy.domain.DirectRule
import com.github.korurg.feature.proxy.domain.HostClassifier
import com.github.korurg.feature.proxy.domain.HostPreference
import com.github.korurg.feature.proxy.domain.ProxyServerSpec
import com.github.korurg.feature.proxy.domain.Route
import com.github.korurg.feature.proxy.domain.RouteOutcome

/**
 * The single place where the config becomes a route order and where the outcome is fed back.
 *
 * Clients ask it per request, so a config change takes effect immediately. It also owns the
 * "this must not be proxied" rules: local addresses, TorrServer and the user's exclusion
 * list are applied here, never in each caller.
 */
class ProxyRouter(private val configuration: ConfigurationService, private val learning: RouteLearningStore) {
    /** Built per call from the live exclusion list: cheap, and always current. */
    fun classifier(): HostClassifier = HostClassifier(config().excludePatterns)

    /** Why [host] will not be proxied. */
    fun directRule(host: String): DirectRule = classifier().ruleFor(host)

    /** Routes for [host], best first, direct always among them. */
    fun routes(host: String): List<Route> = learning.routeOrder(host)

    /** Configured servers in priority order. */
    fun servers(): List<ProxyServerSpec> = config().usableServers.map { it.toSpec() }

    fun record(outcome: RouteOutcome) = learning.record(outcome)

    /** Forgets what was learned, e.g. after the proxy list changed. */
    fun clearLearning() = learning.clear()

    fun pastRoutes(): List<HostPreference> = learning.visible()

    private fun config(): ProxyConfig = configuration.appConfig.proxyConfig
}
