package com.github.korurg.feature.torrserver

import com.github.korurg.configuration.model.TorrServerConfig
import com.github.korurg.feature.torrserver.client.TorrServerClient
import com.github.korurg.feature.torrserver.exception.TorrServerRequestException
import com.github.korurg.feature.torrserver.exception.TorrServerUnavailableException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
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
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        logger.debug { "torrserver: cleanup started" }
        job = scope.launch(ioDispatcher) {
            while (isActive) {
                runCatchingCancellable { tick() }
                    .onFailure { error ->
                        if (error is TorrServerUnavailableException || error is TorrServerRequestException) {
                            logger.warn(error) { "torrserver: cleanup tick failed" }
                        } else {
                            logger.error(error) { "torrserver: cleanup tick failed" }
                        }
                    }
                delay(TICK_MS)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        logger.debug { "torrserver: cleanup stopped" }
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
                    "torrserver: deleting ${torrent.hash.take(HASH_PREFIX_LENGTH)}, " +
                        "older than ${cfg.deleteOlderThanDays}d"
                }
                client.remove(torrent.hash)
            }
    }

    private companion object {
        /** Library changes slowly, so an hourly pass is enough. */
        const val TICK_MS = 60L * 60 * 1000
        const val HASH_PREFIX_LENGTH = 10
    }
}
