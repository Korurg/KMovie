package com.github.korurg.feature.update.domain

/**
 * A stable release version in `MAJOR.MINOR.PATCH` form.
 *
 * Ordering compares each numeric part, so `0.10.0` is newer than `0.9.0`. Only
 * three-part numeric versions are valid; tags like `v1.2.3` are stripped at the
 * GitHub boundary before parsing.
 */
class AppVersion private constructor(
    /** Major version. */
    val major: Int,
    /** Minor version. */
    val minor: Int,
    /** Patch version. */
    val patch: Int,
) : Comparable<AppVersion> {

    override fun compareTo(other: AppVersion): Int {
        val majorOrder = major.compareTo(other.major)
        if (majorOrder != 0) return majorOrder
        val minorOrder = minor.compareTo(other.minor)
        if (minorOrder != 0) return minorOrder
        return patch.compareTo(other.patch)
    }

    override fun equals(other: Any?): Boolean =
        other is AppVersion && major == other.major && minor == other.minor && patch == other.patch

    override fun hashCode(): Int {
        var result = major
        result = 31 * result + minor
        result = 31 * result + patch
        return result
    }

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        private val PATTERN = Regex("""^\d+\.\d+\.\d+$""")

        /** Parses a strict `X.Y.Z` string, or returns `null` when it is not one. */
        fun parse(text: String): AppVersion? {
            if (!PATTERN.matches(text)) return null
            val parts = text.split('.')
            val major = parts[0].toIntOrNull() ?: return null
            val minor = parts[1].toIntOrNull() ?: return null
            val patch = parts[2].toIntOrNull() ?: return null
            return AppVersion(major, minor, patch)
        }
    }
}
