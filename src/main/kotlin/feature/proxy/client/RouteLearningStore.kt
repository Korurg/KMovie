package com.github.korurg.feature.proxy.client

import com.github.korurg.configuration.model.ProxyConfig
import com.github.korurg.configuration.model.ProxyMode
import com.github.korurg.feature.proxy.domain.HostClassifier
import com.github.korurg.feature.proxy.domain.HostPreference
import com.github.korurg.feature.proxy.domain.Route
import com.github.korurg.feature.proxy.domain.RouteLearning
import com.github.korurg.feature.proxy.domain.RouteOutcome
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

private val logger = KotlinLogging.logger {}

/**
 * Picks the order of routes for a host and remembers what worked.
 *
 * The order is computed on every request from the live config, so changing a proxy or the
 * mode takes effect immediately and never rebuilds an HTTP client.
 *
 * In [ProxyMode.AUTO] a route known to work for the host comes first and the other one
 * stays as a fallback inside the same request. With nothing known yet it starts direct:
 * adding a proxy must not add a hop to a service that answers anyway. A failed first route
 * teaches the store and the *next* request is fast; the current one still benefits from
 * OkHttp's own fallback. The learned fact expires after [TTL_MILLIS], because access that
 * broke an hour ago must not be trusted.
 */
class RouteLearningStore(
    private val config: () -> ProxyConfig,
    private val classifier: () -> HostClassifier,
    private val statePath: Path,
    private val json: Json,
    private val clock: () -> Long = System::currentTimeMillis,
    private val ttlMillis: Long = TTL_MILLIS,
) {
    private val entries = ConcurrentHashMap<String, RouteLearning>()

    init {
        load()
    }

    /**
     * Routes to try for [host], best first. Direct is always present: it is the last
     * resort when every proxy fails, and the only route when no proxy applies.
     */
    fun routeOrder(host: String): List<Route> {
        val direct = Route(null)
        val cfg = config()
        if (cfg.mode == ProxyMode.DIRECT_ONLY) return listOf(direct)
        if (classifier().ruleFor(host).isDirect) return listOf(direct)

        val proxies = cfg.usableServers.map { Route(it.toSpec()) }
        if (proxies.isEmpty()) return listOf(direct)

        return when (cfg.mode) {
            ProxyMode.DIRECT_ONLY -> listOf(direct)

            ProxyMode.PROXY_PREFERRED -> proxies + direct

            ProxyMode.AUTO -> when (val learned = fresh(host)) {
                null -> listOf(direct) + proxies

                else -> when {
                    learned.direct -> listOf(direct) + proxies

                    else -> {
                        val first = learned.proxyId
                            ?.let(cfg::serverById)
                            ?.let { Route(it.toSpec()) }
                        // A proxy deleted since is not a route any more.
                        if (first == null) {
                            listOf(direct) + proxies
                        } else {
                            listOf(first) + proxies.filterNot { it.proxy?.id == first.proxy?.id } + direct
                        }
                    }
                }
            }
        }
    }

    /** Records what one request observed; writes the file only when the answer changed. */
    fun record(outcome: RouteOutcome) {
        // Only a host a proxy may actually serve is worth remembering: recording local
        // hosts would fill the file with TorrServer and prove nothing.
        if (classifier().ruleFor(outcome.host).isDirect) return

        val answered = outcome.answered
        if (answered == null) {
            // Everything failed: forget the old answer, so the next request starts from the
            // default order instead of repeating a route that just did not work.
            if (entries.remove(outcome.host) != null) {
                logger.debug { "proxy: forgot the learned route for ${outcome.host} after a failure" }
                persist()
            }
            return
        }

        val next = RouteLearning(
            direct = answered.route.proxy == null,
            proxyId = answered.route.proxy?.id,
            learnedAt = clock(),
        )
        val known = fresh(outcome.host)
        if (known?.direct == next.direct && known.proxyId == next.proxyId) return

        entries[outcome.host] = next
        val route = if (next.direct) "direct" else "proxy ${next.proxyId}"
        logger.debug { "proxy: learned $route for ${outcome.host}" }
        persist()
    }

    /** Forgets everything, e.g. after the user edits the proxy list. */
    fun clear() {
        if (entries.isEmpty()) return
        entries.clear()
        logger.debug { "proxy: cleared learned routes" }
        persist()
    }

    /** The learned routes the settings screen lists. */
    fun visible(): List<HostPreference> {
        val cfg = config()
        return entries.keys.sorted().mapNotNull { host ->
            val learning = fresh(host) ?: return@mapNotNull null
            val label = learning.proxyId?.let(cfg::serverById)?.displayName
            HostPreference(host, learning, label)
        }
    }

    private fun fresh(host: String): RouteLearning? {
        val learning = entries[host] ?: return null
        if (clock() - learning.learnedAt > ttlMillis) {
            entries.remove(host)
            logger.debug { "proxy: the learned route for $host expired" }
            return null
        }
        return learning
    }

    private fun load() {
        val loaded = runCatching {
            if (!Files.isRegularFile(statePath)) return
            json.decodeFromString<Map<String, RouteLearning>>(Files.readString(statePath))
        }.onFailure { logger.warn(it) { "proxy: cannot read learned routes from $statePath" } }
            .getOrNull() ?: return
        entries.putAll(loaded)
    }

    private fun persist() {
        runCatching {
            statePath.parent?.let { Files.createDirectories(it) }
            Files.writeString(statePath, json.encodeToString(entries.toMap()))
        }.onFailure { logger.error(it) { "proxy: cannot save learned routes to $statePath" } }
    }

    companion object {
        /** How long a learned route is trusted; long enough to pay off, short enough to notice a change. */
        const val TTL_MILLIS = 15L * 60 * 1000

        /** State file name. */
        const val STATE_FILE_NAME = "proxy-route.json"
    }
}
