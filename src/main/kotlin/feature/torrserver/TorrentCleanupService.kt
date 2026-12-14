package com.github.korurg.feature.torrserver

import com.github.korurg.configuration.model.TorrServerConfig
import com.github.korurg.feature.torrserver.client.TorrServerClient
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

/**
 * Deletes library torrents older than `deleteOlderThanDays`, together with their
 * disk cache.
 *
 * This is plain client-side housekeeping, not seeding support: TorrServer unloads
 * a torrent 60 seconds after the last reader and its lifetime cannot be raised
 * above that, so keeping a torrent "alive for a week" is not something this class
 * pretends to do. The cleanup only removes entries; `rem` deletes both the library
 * record and the cached pieces.
 */
class TorrentCleanupService(
    private val client: TorrServerClient,
    private val configProvider: () -> TorrServerConfig,
    private val scope: CoroutineScope,
) {
    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.IO) {
            while (isActive) {
                runCatching { tick() }
                    .onFailure { logger.warn(it) { "torrserver: cleanup tick failed" } }
                delay(TICK_MS)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    /** One pass; internal for tests. */
    internal suspend fun tick() {
        val cfg = configProvider()
        val maxAgeSeconds = cfg.deleteOlderThanSeconds
        if (maxAgeSeconds <= 0) return

        val nowSeconds = System.currentTimeMillis() / 1000
        client.list()
            .filter { it.ageSeconds(nowSeconds) > maxAgeSeconds }
            .forEach { torrent ->
                logger.info {
                    "torrserver: deleting ${torrent.hash.take(10)}, " +
                        "older than ${cfg.deleteOlderThanDays}d"
                }
                client.remove(torrent.hash)
            }
    }

    private companion object {
        /** Library changes slowly, so an hourly pass is enough. */
        const val TICK_MS = 60L * 60 * 1000
    }
}
