package com.github.korurg.torrserver

import java.io.File

/** Expands `~` and makes the path absolute: Docker mounts only accept absolute paths. */
fun resolveHostPath(path: String): String {
    val expanded = when {
        path == "~" -> System.getProperty("user.home")
        path.startsWith("~/") -> System.getProperty("user.home") + path.removePrefix("~")
        else -> path
    }
    return File(expanded).absoluteFile.normalize().path
}
