package com.github.korurg.architecture

import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import kotlin.test.Test

class FeatureRoleArchitectureTest {

    @Test
    fun `feature roles keep pure dependencies`() {
        classes()
            .that()
            .resideInAPackage("$ROOT_PACKAGE.feature..")
            .should(keepRolesPure())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    private fun keepRolesPure() =
        object : ArchCondition<JavaClass>("keep root, domain, api, exception and mapper roles pure") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                if (isDiPackage(item.packageName)) return
                val role = roleOf(item.packageName) ?: return
                if (role == "root") {
                    if (!isServiceLike(item) && !topLevelSimpleName(item).endsWith("ServiceKt")) {
                        events.add(
                            SimpleConditionEvent.violated(
                                item,
                                "${item.name} is in feature root; feature root allows only *Service files",
                            ),
                        )
                    }
                    return
                }
                item.directDependenciesFromSelf
                    .map { it.targetClass }
                    .distinct()
                    .filterNot { isCompilerInjectedAnnotation(it) }
                    .filter { isForbiddenDependency(role, item.packageName, it) }
                    .forEach { target ->
                        events.add(
                            SimpleConditionEvent.violated(
                                item,
                                "${item.name} ($role) depends on forbidden ${target.name}",
                            ),
                        )
                    }
            }
        }

    private fun roleOf(packageName: String): String? = when {
        isFeatureRoot(packageName) -> "root"
        isFeatureSubpackage(packageName, "domain") -> "domain"
        isFeatureSubpackage(packageName, "api") -> "api"
        isFeatureSubpackage(packageName, "exception") -> "exception"
        isFeatureSubpackage(packageName, "mapper") -> "mapper"
        else -> null
    }

    private fun isForbiddenDependency(role: String, sourcePackage: String, target: JavaClass): Boolean {
        if (isForbiddenRole(target) || isForbiddenFramework(target)) return true
        val packageName = target.packageName
        if (isAnyUiPackage(packageName) || isDiPackage(packageName)) return true
        return if (role == "mapper") {
            isForbiddenMapperDependency(packageName)
        } else {
            isForbiddenNonMapperDependency(role, sourcePackage, packageName)
        }
    }

    private fun isForbiddenMapperDependency(packageName: String): Boolean {
        val databaseOutsideDomain = isPackageOrChild(packageName, "$ROOT_PACKAGE.database") &&
            !isPackageOrChild(packageName, "$ROOT_PACKAGE.database.domain")
        return databaseOutsideDomain ||
            isPackageOrChild(packageName, "$ROOT_PACKAGE.configuration") ||
            isPackageOrChild(packageName, "$ROOT_PACKAGE.logging")
    }

    private fun isForbiddenNonMapperDependency(role: String, sourcePackage: String, packageName: String): Boolean {
        val forbiddenBase = isPackageOrChild(packageName, "$ROOT_PACKAGE.database") ||
            isPackageOrChild(packageName, "$ROOT_PACKAGE.configuration") ||
            isPackageOrChild(packageName, "$ROOT_PACKAGE.logging")
        if (forbiddenBase) return true
        return isForbiddenOwnFeatureTarget(role, sourcePackage, packageName)
    }

    private fun isForbiddenOwnFeatureTarget(role: String, sourcePackage: String, packageName: String): Boolean {
        val ownFeature = featureName(sourcePackage) ?: return false
        if (featureName(packageName) != ownFeature) return false
        val domainToApiOrMapper = role == "domain" && (
            isFeatureSubpackage(packageName, "api") ||
                isFeatureSubpackage(packageName, "mapper")
            )
        val apiToMapper = role == "api" && isFeatureSubpackage(packageName, "mapper")
        return domainToApiOrMapper || apiToMapper
    }

    private fun isForbiddenRole(target: JavaClass): Boolean = isServiceLike(target) ||
        isRepositoryLike(target) ||
        isStateHolderLike(target) ||
        isUiStateLike(target)

    private fun isForbiddenFramework(target: JavaClass): Boolean = target.packageName.startsWith("org.koin.") ||
        target.packageName.startsWith("org.babyfish.jimmer.") ||
        composeClass().test(target)
}
