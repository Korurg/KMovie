package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable
import java.nio.file.Path

/**
 * Where kmovie keeps its files.
 *
 * Every configurable path is stored relative to this root (`tmdb/posters`,
 * `torrserver/cache`, `kmovie.db`), so moving the whole app data directory is one
 * setting and a fresh config file is readable. A path that is absolute on its own —
 * typed by the user, home-relative with `~`, or a Windows drive path — is used as-is.
 *
 * [root] is expanded to an absolute host path when read, because Docker only accepts
 * absolute mounts.
 */
@Serializable
data class AppPaths(val root: String = DEFAULT_ROOT) {

    /** Absolute path of a configured value: under the root for a relative one. */
    fun resolve(configuredPath: String): String {
        val trimmed = configuredPath.trim()
        if (isAbsolute(trimmed)) return expandHome(trimmed)
        return rootPath().resolve(trimmed).normalize().toString()
    }

    fun rootPath(): Path = Path.of(expandHome(root.trim())).toAbsolutePath().normalize()

    companion object {
        /** Default root. */
        const val DEFAULT_ROOT = "~/.kmovie"

        /** `/abs`, `~/home` and `C:/drive` are absolute; anything else is under the root. */
        fun isAbsolute(path: String): Boolean =
            path.startsWith("/") || path.startsWith("~") || (path.length > 2 && path[1] == ':')

        /** `~` is not expanded by `Path.of`, and Docker needs a real absolute path. */
        fun expandHome(path: String): String = when {
            path == "~" -> System.getProperty("user.home")
            path.startsWith("~/") -> System.getProperty("user.home") + path.removePrefix("~")
            else -> path
        }
    }
}
