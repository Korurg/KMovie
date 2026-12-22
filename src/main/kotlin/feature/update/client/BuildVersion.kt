package com.github.korurg.feature.update.client

/**
 * Version recorded in the running JAR's manifest.
 *
 * Only a versioned release JAR (`Implementation-Version` is `X.Y.Z`) counts as an
 * installed release. Everything else runs as `dev`: IDE runs, thin class directories
 * and JARs built without an `appVersion`.
 */
object BuildVersion {
    private val RELEASE_VERSION = Regex("""^\d+\.\d+\.\d+$""")

    /** `X.Y.Z` for a release JAR, or `null` outside one. */
    fun current(): String? = releaseVersion(BuildVersion::class.java.`package`?.implementationVersion)

    internal fun releaseVersion(implementationVersion: String?): String? =
        implementationVersion?.trim()?.takeIf { RELEASE_VERSION.matches(it) }
}
