package com.github.korurg.tmdb.posters

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.tmdb.api.TmdbClient
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.FileTime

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
class TmdbPosterCache(
    private val client: HttpClient,
    private val configuration: ConfigurationService,
) {
    private val root: Path
        get() = Path.of(configuration.paths.resolve(configuration.appConfig.tmdbConfig.posterCachePath))

    private val limitBytes: Long
        get() = configuration.appConfig.tmdbConfig.posterCacheLimitBytes

    /**
     * Local file for [imagePath] at [size], downloading it when missing or stale.
     *
     * Returns `null` when the image cannot be fetched; the caller then shows a
     * placeholder instead of failing the whole screen.
     */
    suspend fun file(imagePath: String, size: String = "w342"): Path? {
        if (imagePath.isBlank()) return null
        val target = root.resolve(PosterCacheRules.fileName(imagePath, size))
        withContext(Dispatchers.IO) {
            recentlyUsed(target)?.let { return@withContext it }
        }?.let { return it }

        val bytes = download("${TmdbClient.IMAGE_BASE_URL}/$size$imagePath") ?: return null
        return withContext(Dispatchers.IO) { store(target, bytes) }
    }

    /** A fresh file, touched so eviction treats it as recently used. */
    private fun recentlyUsed(path: Path): Path? {
        if (!Files.isRegularFile(path)) return null
        val lastModified = runCatching { Files.getLastModifiedTime(path).toMillis() }.getOrDefault(0L)
        if (!PosterCacheRules.isFresh(System.currentTimeMillis() - lastModified)) return null
        runCatching { Files.setLastModifiedTime(path, FileTime.fromMillis(System.currentTimeMillis())) }
        return path
    }

    private suspend fun download(url: String): ByteArray? = try {
        client.get(url).bodyAsBytes()
    } catch (e: Exception) {
        logger.warn(e) { "tmdb: cannot download poster $url" }
        null
    }

    private fun store(target: Path, bytes: ByteArray?): Path? {
        if (bytes == null || bytes.isEmpty()) return null
        return try {
            Files.createDirectories(target.parent)
            val temp = target.resolveSibling("${target.fileName}.part")
            Files.write(temp, bytes)
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING)
            evictIfOverBudget(target)
            target
        } catch (e: Exception) {
            logger.warn(e) { "tmdb: cannot store poster ${target.fileName}" }
            null
        }
    }

    /** Drops the least recently used posters until the cache fits the budget. */
    private fun evictIfOverBudget(justWritten: Path) {
        val excess = PosterCacheRules.evict(entries(), limitBytes)
        // Never delete what was just written, even if it alone exceeds the budget.
        excess.filter { it.path != justWritten }.forEach { entry ->
            runCatching { Files.deleteIfExists(entry.path) }
                .onFailure { logger.warn(it) { "tmdb: cannot delete cached poster ${entry.path}" } }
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
                            sizeBytes = runCatching { Files.size(path) }.getOrDefault(0L),
                            lastUsedAt = runCatching { Files.getLastModifiedTime(path).toMillis() }.getOrDefault(0L),
                        )
                    }
                    .toList()
            }
        }.onFailure { logger.warn(it) { "tmdb: cannot list the poster cache" } }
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
        entries().forEach { entry -> runCatching { Files.deleteIfExists(entry.path) } }
        return stats()
    }
}
