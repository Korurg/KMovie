package com.github.korurg.architecture

import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import kotlin.test.Test

class DiArchitectureTest {

    @Test
    fun `koin dsl and core live only in composition root`() {
        classes()
            .that()
            .resideInAPackage("$ROOT_PACKAGE..")
            .should(useKoinCoreOnlyInCompositionRoot())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `koin modules live in di packages or composition root`() {
        classes()
            .that()
            .haveSimpleNameEndingWith("ModuleKt")
            .should()
            .resideInAnyPackage("$ROOT_PACKAGE.di..", "$ROOT_PACKAGE.feature.*.di..", ROOT_PACKAGE)
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `di packages contain only koin module files`() {
        classes()
            .that()
            .resideInAnyPackage("$ROOT_PACKAGE.di..", "$ROOT_PACKAGE.feature.*.di..")
            .should(containOnlyModuleFileFacades())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `koin compose is used only in entry points and shell entry point`() {
        classes()
            .that()
            .resideInAPackage("$ROOT_PACKAGE..")
            .should(useKoinComposeOnlyInEntryPoints())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    private fun containOnlyModuleFileFacades() =
        object : ArchCondition<JavaClass>("contain only Koin module file facades") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                if (!topLevelSimpleName(item).endsWith("ModuleKt")) {
                    events.add(
                        SimpleConditionEvent.violated(
                            item,
                            "${item.name} must be part of a *Module.kt file facade",
                        ),
                    )
                }
            }
        }

    private fun useKoinComposeOnlyInEntryPoints() =
        object : ArchCondition<JavaClass>("use koin compose only in entry points") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                if (isAnyEntryPoint(item)) return
                item.directDependenciesFromSelf
                    .map { it.targetClass }
                    .distinct()
                    .filter { it.packageName.startsWith("org.koin.compose") }
                    .forEach { target ->
                        events.add(
                            SimpleConditionEvent.violated(
                                item,
                                "${item.name} uses Koin Compose outside entry point: ${target.name}",
                            ),
                        )
                    }
            }
        }

    private fun useKoinCoreOnlyInCompositionRoot() =
        object : ArchCondition<JavaClass>("use koin dsl/core only in composition root") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                if (isCompositionRootPackage(item.packageName)) return
                item.directDependenciesFromSelf
                    .map { it.targetClass }
                    .distinct()
                    .filter { target ->
                        target.packageName.startsWith("org.koin.dsl") ||
                            (
                                target.packageName.startsWith("org.koin.core") &&
                                    target.name != "org.koin.core.scope.Scope"
                                )
                    }
                    .forEach { target ->
                        events.add(
                            SimpleConditionEvent.violated(
                                item,
                                "${item.name} uses Koin outside composition root: ${target.name}",
                            ),
                        )
                    }
            }
        }
}
