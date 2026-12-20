package com.github.korurg.feature.jackett.client

import io.github.oshai.kotlinlogging.KotlinLogging
import java.nio.file.Files
import java.nio.file.Path

private val logger = KotlinLogging.logger {}

/**
 * Adds every public Cardigann indexer shipped in the Jackett image.
 *
 * Jackett treats an indexer as configured when `Indexers/<id>.json` exists and is a
 * JSON array, so a public indexer only needs an empty `[]`. The seed runs once per
 * connection: a marker file prevents re-adding indexers the user deliberately removed.
 */
object JackettPublicIndexers {
    /** Indexers relative path. */
    const val INDEXERS_RELATIVE_PATH = "Jackett/Indexers"

    /** Marker file. */
    const val MARKER_FILE = ".kmovie-public-indexers"

    private val idPattern = Regex("^[A-Za-z0-9._-]+$")

    /** Shell script listing public Cardigann definition ids from the image. */
    const val LIST_SCRIPT = "grep -l '^type:[[:space:]]*public' /app/Jackett/Definitions/*.yml " +
        "| xargs -n1 grep -H -m1 '^id:[[:space:]]*' | sed 's/.*:id:[[:space:]]*//'"

    fun parseIds(output: String): List<String> {
        val ids = output.lineSequence()
            .map { it.trim() }
            .filter { idPattern.matches(it) }
            .distinct()
            .sorted()
            .toList()
        logger.debug { "jackett: parsed ${ids.size} public indexer ids" }
        return ids
    }

    /** Writes `[]` for each id that has no config file yet; returns how many were created. */
    fun seed(indexersDir: Path, ids: List<String>): Int {
        Files.createDirectories(indexersDir)
        var created = 0
        for (id in ids) {
            val file = indexersDir.resolve("$id.json")
            if (Files.exists(file)) continue
            Files.writeString(file, "[]")
            created++
        }
        return created
    }
}
