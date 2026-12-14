package com.github.korurg.feature.proxy

import com.github.korurg.configuration.model.TmdbConfig

/**
 * Builds the target list from the current config: TMDB (only when it is switched on), every
 * Jackett instance, and the TorrServer container.
 */
object ProbeTargets {

    fun from(
        tmdb: TmdbConfig,
        jackettUrls: List<String>,
        torrServerPort: Int,
    ): List<ProbeTarget> {
        val targets = linkedSetOf<ProbeTarget>()

        if (tmdb.enabled) {
            targets += ProbeTarget(
                label = HOST_TMDB_API,
                host = HOST_TMDB_API,
                url = "$TMDB_API/configuration",
                local = false,
            )
            targets += ProbeTarget(
                label = HOST_TMDB_IMAGE,
                host = HOST_TMDB_IMAGE,
                url = "$TMDB_IMAGE/w92",
                local = false,
            )
        }

        jackettUrls
            .map { it.trim().trimEnd('/') }
            .filter { it.isNotBlank() }
            .forEach { url ->
                val host = runCatching { java.net.URI(url).host }.getOrNull()
                    ?: return@forEach
                targets += ProbeTarget(
                    label = "Jackett $host",
                    host = host,
                    url = "$url/api/v2.0/indexers/all/results",
                    local = false,
                )
            }

        targets += ProbeTarget(
            label = "TorrServer",
            host = LOOPBACK,
            url = "http://$LOOPBACK:$torrServerPort/echo",
            local = true,
        )

        return targets.toList()
    }

    private const val HOST_TMDB_API = "api.themoviedb.org"
    private const val HOST_TMDB_IMAGE = "image.tmdb.org"
    private const val LOOPBACK = "127.0.0.1"

    // The probe only needs the address: copying the strings here keeps the proxy layer
    // from importing the TMDB client just to read two constants.
    private const val TMDB_API = "https://api.themoviedb.org/3"
    private const val TMDB_IMAGE = "https://image.tmdb.org/t/p"
}
