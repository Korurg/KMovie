package com.github.korurg.architecture

import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.JavaModifier
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent

internal const val ROOT_PACKAGE = "com.github.korurg"

internal val productionClasses by lazy {
    ClassFileImporter()
        .withImportOption(ImportOption.DoNotIncludeTests())
        .importPackages(ROOT_PACKAGE)
}

internal val INTEGRATION_FEATURES = setOf("tmdb", "jackett", "torrserver", "docker", "proxy")

internal val ORCHESTRATOR_FEATURES = setOf(
    "title",
    "search",
    "library",
    "torrents",
    "collection",
    "recommendation",
    "playback",
    "home",
)

internal val SHELL_ALLOWED_SERVICES = setOf(
    "ConfigurationService",
    "TorrServerService",
    "PlaybackService",
    "UpdateService",
)

internal fun featureName(packageName: String): String? {
    val prefix = "$ROOT_PACKAGE.feature."
    if (!packageName.startsWith(prefix)) return null
    return packageName.removePrefix(prefix).substringBefore('.').takeIf { it.isNotEmpty() }
}

internal fun isFeaturePackage(packageName: String): Boolean = packageName.startsWith("$ROOT_PACKAGE.feature.")

internal fun featureSubpackageName(packageName: String): String? {
    val feature = featureName(packageName) ?: return null
    return packageName.removePrefix("$ROOT_PACKAGE.feature.$feature").removePrefix(".").ifEmpty { null }
}

internal fun isFeatureRoot(packageName: String): Boolean =
    featureName(packageName) != null && featureSubpackageName(packageName) == null

internal fun isFeatureSubpackage(packageName: String, subpackage: String): Boolean =
    featureSubpackageName(packageName)?.let { it == subpackage || it.startsWith("$subpackage.") } == true

internal fun isFeatureDomain(packageName: String): Boolean = isFeatureSubpackage(packageName, "domain")

internal fun isFeatureMapper(packageName: String): Boolean = isFeatureSubpackage(packageName, "mapper")

internal fun isUiPackage(packageName: String): Boolean {
    if (!isFeaturePackage(packageName)) return false
    val parts = packageName.removePrefix("$ROOT_PACKAGE.feature.").split('.')
    return parts.size >= 2 && parts[1] == "ui"
}

internal fun isUiRootPackage(packageName: String): Boolean =
    packageName == "$ROOT_PACKAGE.ui" || packageName.startsWith("$ROOT_PACKAGE.ui.")

internal fun isShellPackage(packageName: String): Boolean =
    packageName == "$ROOT_PACKAGE.ui.shell" || packageName.startsWith("$ROOT_PACKAGE.ui.shell.")

internal fun isAnyUiPackage(packageName: String): Boolean = isUiPackage(packageName) || isUiRootPackage(packageName)

internal fun isDiPackage(packageName: String): Boolean {
    if (packageName == "$ROOT_PACKAGE.di" || packageName.startsWith("$ROOT_PACKAGE.di.")) return true
    if (!isFeaturePackage(packageName)) return false
    val parts = packageName.removePrefix("$ROOT_PACKAGE.feature.").split('.')
    return parts.size >= 2 && parts[1] == "di"
}

internal fun isCompositionRootPackage(packageName: String): Boolean =
    isDiPackage(packageName) || packageName == ROOT_PACKAGE

internal fun topLevelSimpleName(item: JavaClass): String = item.name.substringAfterLast('.').substringBefore('$')

internal fun isTopLevelClass(item: JavaClass): Boolean = !item.name.substringAfterLast('.').contains('$')

internal fun isSyntheticClass(item: JavaClass): Boolean =
    item.name.contains('$') || JavaModifier.SYNTHETIC in item.modifiers

internal fun isProjectClass(item: JavaClass): Boolean =
    item.packageName == ROOT_PACKAGE || item.packageName.startsWith("$ROOT_PACKAGE.")

internal fun isServiceLike(item: JavaClass): Boolean =
    isProjectClass(item) && topLevelSimpleName(item).endsWith("Service")

internal fun isRepositoryLike(item: JavaClass): Boolean =
    isProjectClass(item) && topLevelSimpleName(item).endsWith("Repository")

internal fun isStateHolderLike(item: JavaClass): Boolean =
    isProjectClass(item) && !isSyntheticClass(item) && topLevelSimpleName(item).endsWith("StateHolder")

internal fun isUiStateLike(item: JavaClass): Boolean =
    isProjectClass(item) && topLevelSimpleName(item).endsWith("UiState")

internal fun isShellAllowedService(target: JavaClass): Boolean =
    isServiceLike(target) && topLevelSimpleName(target) in SHELL_ALLOWED_SERVICES

internal fun serviceClasses() = object : DescribedPredicate<JavaClass>("are service classes") {
    override fun test(input: JavaClass): Boolean = isServiceLike(input)
}

internal fun repositoryClasses() = object : DescribedPredicate<JavaClass>("are repository classes") {
    override fun test(input: JavaClass): Boolean = isRepositoryLike(input)
}

internal fun stateHolderClasses() = object : DescribedPredicate<JavaClass>("are state holder classes") {
    override fun test(input: JavaClass): Boolean = isStateHolderLike(input)
}

internal fun uiStateClasses() = object : DescribedPredicate<JavaClass>("are ui state classes") {
    override fun test(input: JavaClass): Boolean = isUiStateLike(input)
}

internal fun entryPointClasses() = object : DescribedPredicate<JavaClass>("are screen entry points") {
    override fun test(input: JavaClass): Boolean = isEntryPoint(input) && isTopLevelClass(input)
}

internal fun shellEntryPointClasses() = object : DescribedPredicate<JavaClass>("are shell entry points") {
    override fun test(input: JavaClass): Boolean = isShellEntryPoint(input)
}

internal fun isUiCode(item: JavaClass): Boolean {
    if (!isAnyUiPackage(item.packageName)) return false
    val topLevel = topLevelSimpleName(item)
    return !topLevel.endsWith("StateHolder") && !topLevel.endsWith("UiState")
}

internal fun isEntryPoint(item: JavaClass): Boolean {
    if (!isUiPackage(item.packageName)) return false
    val name = topLevelSimpleName(item)
    return name.matches(Regex(".*(Page|Host|Menu)Kt"))
}

internal fun isShellEntryPoint(item: JavaClass): Boolean {
    if (!isShellPackage(item.packageName) || !isTopLevelClass(item)) return false
    return topLevelSimpleName(item).matches(Regex("(MainWindow|ShellHost)Kt"))
}

internal fun isAnyEntryPoint(item: JavaClass): Boolean =
    isEntryPoint(item) || isShellEntryPoint(item) || isNestedShellEntryPoint(item)

internal fun isNestedShellEntryPoint(item: JavaClass): Boolean {
    if (isTopLevelClass(item) || !isShellPackage(item.packageName)) return false
    return topLevelSimpleName(item).matches(Regex("(MainWindow|ShellHost)Kt"))
}

internal fun isPublicFeatureEntryPoint(target: JavaClass): Boolean = isTopLevelClass(target) && isEntryPoint(target)

internal fun isAllowedOrchestratorEntryPointDependency(item: JavaClass, target: JavaClass): Boolean {
    val sourceFeature = featureName(item.packageName) ?: return false
    val targetFeature = featureName(target.packageName) ?: return false
    if (sourceFeature == targetFeature || sourceFeature in INTEGRATION_FEATURES ||
        targetFeature in INTEGRATION_FEATURES
    ) {
        return false
    }
    if (sourceFeature !in ORCHESTRATOR_FEATURES || !isEntryPoint(item)) return false
    return isPublicFeatureEntryPoint(target) || isFeatureDomain(target.packageName)
}

internal fun isPublicSettingsMenu(target: JavaClass): Boolean = featureName(target.packageName) != null &&
    isUiPackage(target.packageName) &&
    (target.simpleName.endsWith("SettingsMenu") || target.simpleName.endsWith("SettingsMenuKt"))

internal fun isAllowedFeatureEdge(from: String, to: String): Boolean {
    if (from in INTEGRATION_FEATURES) {
        return from in setOf("torrserver", "jackett") && to == "docker"
    }
    if (to in INTEGRATION_FEATURES) return true
    return from in ORCHESTRATOR_FEATURES
}

internal fun isCrossFeatureDependencyAllowed(item: JavaClass, target: JavaClass): Boolean {
    val sourceFeature = featureName(item.packageName) ?: return false
    val targetFeature = featureName(target.packageName) ?: return false
    if (sourceFeature == targetFeature || !isAllowedFeatureEdge(sourceFeature, targetFeature)) return false
    return if (sourceFeature in INTEGRATION_FEATURES || targetFeature in INTEGRATION_FEATURES) {
        isIntegrationCrossFeatureDependencyAllowed(item, target)
    } else {
        isProductCrossFeatureDependencyAllowed(item, target)
    }
}

private fun isIntegrationCrossFeatureDependencyAllowed(item: JavaClass, target: JavaClass): Boolean {
    val targetIsDomain = isFeatureDomain(target.packageName)
    return when {
        isServiceLike(item) -> isServiceLike(target) || targetIsDomain
        isFeatureDomain(item.packageName) || isFeatureMapper(item.packageName) -> targetIsDomain
        else -> false
    }
}

private fun isProductCrossFeatureDependencyAllowed(item: JavaClass, target: JavaClass): Boolean = when {
    isAllowedOrchestratorEntryPointDependency(item, target) -> true
    isServiceLike(item) -> isServiceLike(target) || isFeatureDomain(target.packageName)
    isFeatureMapper(item.packageName) -> isFeatureDomain(target.packageName)
    else -> false
}

internal fun dependOnOtherFeaturesOnlyByAllowedBoundary() =
    object : ArchCondition<JavaClass>("depend on another feature only by an allowed boundary") {
        override fun check(item: JavaClass, events: ConditionEvents) {
            if (isDiPackage(item.packageName)) return
            val sourceFeature = featureName(item.packageName) ?: return
            item.directDependenciesFromSelf
                .map { it.targetClass }
                .distinct()
                .filter { target -> featureName(target.packageName)?.let { it != sourceFeature } == true }
                .forEach { target ->
                    val targetFeature = featureName(target.packageName) ?: return@forEach
                    if (!isAllowedFeatureEdge(sourceFeature, targetFeature)) {
                        events.add(
                            SimpleConditionEvent.violated(
                                item,
                                "${item.name} uses forbidden feature edge $sourceFeature -> $targetFeature",
                            ),
                        )
                    } else if (!isCrossFeatureDependencyAllowed(item, target)) {
                        events.add(
                            SimpleConditionEvent.violated(
                                item,
                                "${item.name} cannot depend on ${target.name} across features; " +
                                    "allowed: service -> service/domain, mapper -> domain, " +
                                    "orchestrator entry point -> public entry point/domain",
                            ),
                        )
                    }
                }
        }
    }

internal fun uiDependsOnlyOnOwnFeature() =
    object : ArchCondition<JavaClass>("depend only on classes from the same feature") {
        override fun check(item: JavaClass, events: ConditionEvents) {
            val sourceFeature = featureName(item.packageName) ?: return
            item.directDependenciesFromSelf
                .map { it.targetClass }
                .distinct()
                .filter { target -> featureName(target.packageName)?.let { it != sourceFeature } == true }
                .filterNot { target -> isAllowedOrchestratorEntryPointDependency(item, target) }
                .forEach { target ->
                    events.add(
                        SimpleConditionEvent.violated(
                            item,
                            "${item.name} depends on ${target.name} from another feature",
                        ),
                    )
                }
        }
    }

internal fun repositoryOrDatabaseClass() =
    object : DescribedPredicate<JavaClass>("is a repository, database or jimmer class") {
        override fun test(input: JavaClass): Boolean = input.simpleName.endsWith("Repository") ||
            input.packageName == "$ROOT_PACKAGE.database" ||
            input.packageName.startsWith("$ROOT_PACKAGE.database.") ||
            input.packageName.startsWith("org.babyfish.jimmer.")
    }

internal fun jimmerClass() = object : DescribedPredicate<JavaClass>("is a jimmer class") {
    override fun test(input: JavaClass): Boolean = input.packageName.startsWith("org.babyfish.jimmer.")
}

internal fun composeClass() = object : DescribedPredicate<JavaClass>("is a Compose class") {
    override fun test(input: JavaClass): Boolean = input.packageName.startsWith("androidx.compose.") &&
        input.name != "androidx.compose.runtime.internal.StabilityInferred"
}

internal fun isCompilerInjectedAnnotation(input: JavaClass): Boolean =
    input.name == "androidx.compose.runtime.internal.StabilityInferred" ||
        input.packageName == "org.jetbrains.annotations" ||
        input.packageName.startsWith("org.jetbrains.annotations.")

internal fun isAllowedComposeAnnotation(input: JavaClass): Boolean =
    input.name == "androidx.compose.runtime.Immutable" ||
        input.name == "androidx.compose.runtime.Stable"

internal fun isPackageOrChild(packageName: String, base: String): Boolean =
    packageName == base || packageName.startsWith("$base.")

internal fun networkOrProcessClient() = object : DescribedPredicate<JavaClass>("is a network or process client") {
    override fun test(input: JavaClass): Boolean {
        val packageName = input.packageName
        val simpleName = topLevelSimpleName(input)
        return packageName.startsWith("io.ktor.client") ||
            packageName.startsWith("java.net.http") ||
            input.name in setOf(
                "java.lang.ProcessBuilder",
                "java.lang.Process",
                "java.lang.Runtime",
                "java.awt.Desktop",
                "java.awt.FileDialog",
                "java.net.HttpURLConnection",
                "java.net.Socket",
                "java.net.URL",
                "java.net.URLConnection",
            ) ||
            simpleName.endsWith("Client") ||
            simpleName.endsWith("Cli") ||
            simpleName == "HttpClientFactory" ||
            simpleName in setOf("VlcLocator", "VlcStatusReader", "VlcTrackSwitcher")
    }
}

internal fun noUnstructuredConcurrency() =
    object : ArchCondition<JavaClass>("not use GlobalScope, runBlocking or Dispatchers.Main") {
        override fun check(item: JavaClass, events: ConditionEvents) {
            item.directDependenciesFromSelf
                .map { it.targetClass }
                .distinct()
                .filter { it.name == "kotlinx.coroutines.GlobalScope" }
                .forEach { target ->
                    events.add(
                        SimpleConditionEvent.violated(
                            item,
                            "${item.name} uses GlobalScope (${target.name})",
                        ),
                    )
                }
            item.methodCallsFromSelf
                .filter { call ->
                    val owner = call.target.owner.name
                    val name = call.target.name
                    (owner == "kotlinx.coroutines.BuildersKt" && name.startsWith("runBlocking")) ||
                        (owner == "kotlinx.coroutines.Dispatchers" && name == "getMain")
                }
                .forEach { call ->
                    events.add(
                        SimpleConditionEvent.violated(
                            item,
                            "${item.name} calls unstructured concurrency: ${call.target.fullName}",
                        ),
                    )
                }
        }
    }
