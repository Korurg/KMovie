package com.github.korurg.feature.torrserver.storage

import java.nio.file.Files
import java.nio.file.Path

/** Nearest existing ancestor of [path], used to read the file store before the cache exists. */
internal fun nearestExisting(path: Path): Path =
    generateSequence(path) { it.parent }.firstOrNull { Files.exists(it) } ?: path

/** Recursive cache directory size, used only when the server reports no cache bytes. */
internal fun directorySize(root: Path): Long {
    if (!Files.isDirectory(root)) return 0
    var bytes = 0L
    runCatching {
        Files.walk(root).use { stream ->
            stream.filter { Files.isRegularFile(it) }.forEach { file ->
                bytes += runCatching { Files.size(file) }.getOrDefault(0L)
            }
        }
    }
    return bytes
}
