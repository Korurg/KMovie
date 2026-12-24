package com.github.korurg.feature.tmdb

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.tmdb.client.TmdbClient
import com.github.korurg.feature.tmdb.posters.PosterCacheEntry
import com.github.korurg.feature.tmdb.posters.PosterCacheRules
import com.github.korurg.feature.tmdb.posters.PosterCacheStats
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.FileTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

private val logger = KotlinLogging.logger {}

/**
 * On-disk poster cache.
 *
 * Posters dominate the traffic of a browsable catalog, so each one is fetched once
 * into `~/.kmovie/tmdb/posters`, shown from disk afterwards and only re-downloaded
 * after [PosterCacheRules.MAX_AGE_DAYS] days.
 *
 * The cache is bounded by the user's limit: when a download pushes it over the budget,
 * least-recently-used files are deleted. All file work happens on the IO dispatcher,
 * because posters are requested from composition.
 */
class TmdbPosterService(
    private val client: HttpClient,
    private val configuration: ConfigurationService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val root: Path
        get() = Path.of(configuration.paths.resolve(configuration.appConfig.tmdbConfig.posterCachePath))

    private val limitBytes: Long
        get() = configuration.appConfig.tmdbConfig.posterCacheLimitBytes

    /** One lock per cached file, so parallel requests for it download once. */
    private val locks = ConcurrentHashMap<String, Mutex>()

    /** Throttles download failures: a broken network logs one warning, not one per poster. */
    private val downloadFailing = AtomicBoolean(false)

    /**
     * Local file for [imagePath] at [size], downloading it when missing or stale.
     *
     * Returns `null` when the image is neither cached nor fetchable; the caller then
     * shows a placeholder instead of failing the whole screen. A poster requested by
     * several cells at once is downloaded once: without the per-file lock they all
     * wrote the same `.part` file and raced the final move.
     *
     * Two cases never reach the network: the integration is switched off, and the
     * download failed. Both answer the file already on disk, however old it is — a
     * linked title keeps its poster offline, and showing a two-month-old poster beats
     * a hole in the rail. A failed download does not touch the file's age, so the next
     * online visit refreshes it.
     */
    suspend fun file(imagePath: String, size: String = "w342"): Path? {
        if (imagePath.isBlank()) return null
        val target = root.resolve(PosterCacheRules.fileName(imagePath, size))
        val key = target.toString()
        val lock = locks.computeIfAbsent(key) { Mutex() }
        return lock.withLock {
            withContext(ioDispatcher) {
                recentlyUsed(target)?.let { return@withContext it }
            }?.let { return@withLock it }

            if (!configuration.appConfig.tmdbConfig.configured) {
                return@withLock withContext(ioDispatcher) { cachedFile(target) }
            }
            val bytes = download("${TmdbClient.IMAGE_BASE_URL}/$size$imagePath")
            val stored = if (bytes == null) null else withContext(ioDispatcher) { store(target, bytes) }
            withContext(ioDispatcher) { stored ?: cachedFile(target) }
        }
    }

    /** A file on disk, however old: the last resort when the download failed. */
    private fun cachedFile(path: Path): Path? = if (Files.isRegularFile(path)) path else null

    /** A fresh file, touched so eviction treats it as recently used. */
    private fun recentlyUsed(path: Path): Path? {
        if (!Files.isRegularFile(path)) return null
        val lastModified = runCatching { Files.getLastModifiedTime(path).toMillis() }
            .onFailure { logger.debug(it) { "tmdb: cannot read poster timestamp ${path.fileName}" } }
            .getOrDefault(0L)
        if (!PosterCacheRules.isFresh(System.currentTimeMillis() - lastModified)) return null
        runCatching { Files.setLastModifiedTime(path, FileTime.fromMillis(System.currentTimeMillis())) }
            .onFailure { logger.debug(it) { "tmdb: cannot touch poster ${path.fileName}" } }
        return path
    }

    private suspend fun download(url: String): ByteArray? = runCatchingCancellable { client.get(url).bodyAsBytes() }
        .onSuccess {
            if (downloadFailing.compareAndSet(true, false)) {
                logger.info { "tmdb: poster downloads recovered" }
            }
        }
        .onFailure { error ->
            if (downloadFailing.compareAndSet(false, true)) {
                logger.warn(error) { "tmdb: cannot download poster $url" }
            } else {
                logger.debug(error) { "tmdb: poster download still failing" }
            }
        }
        .getOrNull()

    private fun store(target: Path, bytes: ByteArray): Path? {
        if (bytes.isEmpty()) return null
        return runCatching {
            Files.createDirectories(target.parent)
            // A unique temporary file: even if two writers for the same target ever
            // meet, they neither share nor move the same `.part` file.
            val temp = Files.createTempFile(target.parent, "${target.fileName}.", ".part")
            Files.write(temp, bytes)
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING)
            evictIfOverBudget(target)
            target
        }.onFailure { error ->
            logger.error(error) { "tmdb: cannot store poster ${target.fileName}" }
        }.getOrNull()
    }

    /** Drops the least recently used posters until the cache fits the budget. */
    private fun evictIfOverBudget(justWritten: Path) {
        val excess = PosterCacheRules.evict(entries(), limitBytes)
        // Never delete what was just written, even if it alone exceeds the budget.
        excess.filter { it.path != justWritten }.forEach { entry ->
            runCatching { Files.deleteIfExists(entry.path) }
                .onFailure { logger.error(it) { "tmdb: cannot delete cached poster ${entry.path}" } }
        }
    }

    private fun entries(): List<PosterCacheEntry> {
        val dir = root
        if (!Files.isDirectory(dir)) return emptyList()
        return runCatching {
            Files.list(dir).use { stream ->
                stream.filter { Files.isRegularFile(it) && !it.fileName.toString().endsWith(".part") }
                    .map { path ->
                        PosterCacheEntry(
                            path = path,
                            sizeBytes = runCatching { Files.size(path) }
                                .onFailure { logger.debug(it) { "tmdb: cannot read poster size $path" } }
                                .getOrDefault(0L),
                            lastUsedAt = runCatching { Files.getLastModifiedTime(path).toMillis() }
                                .onFailure { logger.debug(it) { "tmdb: cannot read poster timestamp $path" } }
                                .getOrDefault(0L),
                        )
                    }
                    .toList()
            }
        }.onFailure { logger.error(it) { "tmdb: cannot list the poster cache" } }
            .getOrDefault(emptyList())
    }

    /** Files and bytes currently held by the cache; blocking, call it off the UI thread. */
    fun stats(): PosterCacheStats {
        val list = entries()
        return PosterCacheStats(
            files = list.size,
            bytes = list.sumOf { it.sizeBytes },
            limitBytes = limitBytes,
        )
    }

    /** Empties the cache; used by the settings screen. Blocking, off the UI thread. */
    fun clear(): PosterCacheStats {
        entries().forEach { entry ->
            runCatching { Files.deleteIfExists(entry.path) }
                .onFailure { logger.error(it) { "tmdb: cannot delete cached poster ${entry.path}" } }
        }
        return stats()
    }
}
