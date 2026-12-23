package com.github.korurg.configuration.model

/**
 * Launch profile: selects the config folder and the data root of a fresh install.
 *
 * [MAIN] keeps the historical `~/.kmovie` location for installed releases; [DEV]
 * isolates source builds and nightlies in `~/.kmovie-dev`, so their config, database,
 * caches and logs never mix with the main profile.
 *
 * @property argument name accepted by [PROFILE_OPTION].
 * @property dataRoot folder where the profile keeps its files by default.
 */
enum class AppProfile(val argument: String, val dataRoot: String) {
    /** Installed releases keep the historical `~/.kmovie` location. */
    MAIN("main", AppPaths.DEFAULT_ROOT),

    /** Source builds and nightlies live in `~/.kmovie-dev`. */
    DEV("dev", "~/.kmovie-dev"),
    ;

    /** Config written on a fresh profile install: the data root starts as this profile's own folder. */
    fun defaultConfig(): AppConfig = AppConfig(paths = AppPaths(dataRoot))

    companion object {
        /** Launch argument that selects a profile explicitly. */
        const val PROFILE_OPTION = "--profile"

        private const val PROFILE_PREFIX = "$PROFILE_OPTION="

        /**
         * Picks the profile from [args] or, without an explicit option, from the build:
         * a versioned release JAR runs in [MAIN], everything else (Gradle, IDE, nightly) in [DEV].
         *
         * Supports `--profile=dev` and `--profile dev`; an unknown or missing name fails
         * before the app opens its config, so a typo cannot write into the wrong profile.
         */
        fun select(args: List<String>, releaseBuild: Boolean): AppProfile =
            fromArgs(args) ?: if (releaseBuild) MAIN else DEV

        private fun fromArgs(args: List<String>): AppProfile? {
            var selected: AppProfile? = null
            var index = 0
            while (index < args.size) {
                val arg = args[index]
                val value = when {
                    arg == PROFILE_OPTION -> {
                        index++
                        require(index < args.size) { "$PROFILE_OPTION requires a profile name" }
                        args[index]
                    }

                    arg.startsWith(PROFILE_PREFIX) -> arg.removePrefix(PROFILE_PREFIX)

                    else -> {
                        index++
                        continue
                    }
                }
                val profile = profileFor(value)
                require(selected == null || selected == profile) {
                    "Conflicting profiles: ${selected?.argument} and ${profile.argument}"
                }
                selected = profile
                index++
            }
            return selected
        }

        private fun profileFor(value: String): AppProfile = entries.firstOrNull { it.argument == value }
            ?: throw IllegalArgumentException(
                "Unknown profile '$value'; expected ${entries.joinToString { it.argument }}",
            )
    }
}
