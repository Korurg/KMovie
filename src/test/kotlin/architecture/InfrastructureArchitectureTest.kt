package com.github.korurg.architecture

import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import kotlin.test.Test

class InfrastructureArchitectureTest {

    @Test
    fun `infrastructure does not depend on features database or ui`() {
        classes()
            .that()
            .resideInAnyPackage(
                "$ROOT_PACKAGE.shared..",
                "$ROOT_PACKAGE.configuration..",
                "$ROOT_PACKAGE.logging..",
            )
            .should(keepInfrastructureIndependent())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `shared does not depend on configuration or logging`() {
        classes()
            .that()
            .resideInAPackage("$ROOT_PACKAGE.shared..")
            .should(keepSharedIndependent())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    private fun keepSharedIndependent() =
        object : ArchCondition<JavaClass>("shared does not depend on configuration or logging") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                item.directDependenciesFromSelf
                    .map { it.targetClass }
                    .distinct()
                    .filterNot { isCompilerInjectedAnnotation(it) }
                    .filter { target ->
                        isPackageOrChild(target.packageName, "$ROOT_PACKAGE.configuration") ||
                            isPackageOrChild(target.packageName, "$ROOT_PACKAGE.logging")
                    }
                    .forEach { target ->
                        events.add(
                            SimpleConditionEvent.violated(
                                item,
                                "${item.name} depends on forbidden ${target.name}",
                            ),
                        )
                    }
            }
        }

    private fun keepInfrastructureIndependent() =
        object : ArchCondition<JavaClass>("keep shared configuration and logging independent") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                item.directDependenciesFromSelf
                    .map { it.targetClass }
                    .distinct()
                    .filterNot { isCompilerInjectedAnnotation(it) }
                    .filter { isForbiddenInfraDependency(it) }
                    .forEach { target ->
                        events.add(
                            SimpleConditionEvent.violated(
                                item,
                                "${item.name} depends on forbidden ${target.name}",
                            ),
                        )
                    }
            }
        }

    private fun isForbiddenInfraDependency(target: JavaClass): Boolean {
        val packageName = target.packageName
        return isFeaturePackage(packageName) ||
            packageName == "$ROOT_PACKAGE.database" ||
            packageName.startsWith("$ROOT_PACKAGE.database.") ||
            packageName == "$ROOT_PACKAGE.ui" ||
            packageName.startsWith("$ROOT_PACKAGE.ui.") ||
            packageName.startsWith("org.koin.") ||
            composeClass().test(target)
    }
}
