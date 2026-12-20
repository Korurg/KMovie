package com.github.korurg.architecture

import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import kotlin.test.Test

class UiArchitectureTest {

    @Test
    fun `ui does not depend on services`() {
        classes()
            .that()
            .resideInAnyPackage("$ROOT_PACKAGE.ui..", "$ROOT_PACKAGE.feature.*.ui..")
            .should(uiDoesNotDependOn(forbiddenDependency("services", servicePredicate())))
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `ui does not depend on repositories or database`() {
        classes()
            .that()
            .resideInAnyPackage("$ROOT_PACKAGE.ui..", "$ROOT_PACKAGE.feature.*.ui..")
            .should(uiDoesNotDependOn(forbiddenDependency("repositories or database", repositoryOrDatabaseClass())))
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `ui does not depend on configuration`() {
        classes()
            .that()
            .resideInAnyPackage("$ROOT_PACKAGE.ui..", "$ROOT_PACKAGE.feature.*.ui..")
            .should(uiDoesNotDependOn(forbiddenDependency("configuration", configurationPredicate())))
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `ui does not depend on network or process clients`() {
        classes()
            .that()
            .resideInAnyPackage("$ROOT_PACKAGE.ui..", "$ROOT_PACKAGE.feature.*.ui..")
            .should(uiDoesNotDependOn(forbiddenDependency("network or process clients", networkOrProcessClient())))
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `ui does not depend on di`() {
        noClasses()
            .that()
            .resideInAnyPackage("$ROOT_PACKAGE.ui..", "$ROOT_PACKAGE.feature.*.ui..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("$ROOT_PACKAGE.di..", "$ROOT_PACKAGE.feature.*.di..")
            .check(productionClasses)
    }

    @Test
    fun `only screen entry points use state holders and koin`() {
        classes()
            .that()
            .resideInAnyPackage("$ROOT_PACKAGE.ui..", "$ROOT_PACKAGE.feature.*.ui..")
            .should(onlyEntryPointsUseStateHoldersAndKoin())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `ui components do not depend on state holders or services`() {
        noClasses()
            .that()
            .resideInAnyPackage(
                "$ROOT_PACKAGE.feature.*.ui.components..",
                "$ROOT_PACKAGE.ui.shell.components..",
                "$ROOT_PACKAGE.ui.widgets..",
            )
            .should()
            .dependOnClassesThat(stateHolderOrService())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `ui widgets do not depend on features`() {
        noClasses()
            .that()
            .resideInAPackage("$ROOT_PACKAGE.ui.widgets..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("$ROOT_PACKAGE.feature..")
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `screen entry points are composable`() {
        classes()
            .that(entryPointClasses())
            .should(haveComposableMethod())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `shell entry points are composable`() {
        classes()
            .that(shellEntryPointClasses())
            .should(haveComposableMethod())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `ui does not create state holders`() {
        classes()
            .that()
            .resideInAnyPackage("$ROOT_PACKAGE.ui..", "$ROOT_PACKAGE.feature.*.ui..")
            .should(doNotCallStateHolderConstructors())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    private fun uiDoesNotDependOn(forbidden: ForbiddenDependency) =
        object : ArchCondition<JavaClass>("not depend on ${forbidden.description} in UI code") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                if (!isUiCode(item)) return
                item.directDependenciesFromSelf
                    .map { it.targetClass }
                    .distinct()
                    .filter { forbidden.predicate.test(it) }
                    .forEach { target ->
                        events.add(
                            SimpleConditionEvent.violated(
                                item,
                                "${item.name} depends on ${target.name}",
                            ),
                        )
                    }
            }
        }

    private fun onlyEntryPointsUseStateHoldersAndKoin() =
        object : ArchCondition<JavaClass>("restrict state holders and koin to entry points") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                if (!isUiCode(item) || isAnyEntryPoint(item)) return
                item.directDependenciesFromSelf
                    .map { it.targetClass }
                    .distinct()
                    .filter { target ->
                        isStateHolderLike(target) ||
                            target.packageName.startsWith("org.koin.")
                    }
                    .forEach { target ->
                        events.add(
                            SimpleConditionEvent.violated(
                                item,
                                "${item.name} depends on ${target.name}, allowed only in *Page/*Host/*Menu",
                            ),
                        )
                    }
            }
        }

    private fun haveComposableMethod() = object : ArchCondition<JavaClass>("contain a @Composable method") {
        override fun check(item: JavaClass, events: ConditionEvents) {
            val hasComposable = item.methods.any { method ->
                method.annotations.any { it.rawType.name == "androidx.compose.runtime.Composable" }
            }
            if (!hasComposable) {
                events.add(
                    SimpleConditionEvent.violated(
                        item,
                        "${item.name} is an entry point but has no @Composable method",
                    ),
                )
            }
        }
    }

    private fun forbiddenDependency(description: String, predicate: DescribedPredicate<JavaClass>) =
        ForbiddenDependency(description, predicate)

    private fun servicePredicate() = object : DescribedPredicate<JavaClass>("service") {
        override fun test(input: JavaClass): Boolean = isServiceLike(input)
    }

    private fun configurationPredicate() = object : DescribedPredicate<JavaClass>("configuration") {
        override fun test(input: JavaClass): Boolean = input.packageName == "$ROOT_PACKAGE.configuration" ||
            input.packageName.startsWith("$ROOT_PACKAGE.configuration.")
    }

    private fun stateHolderOrService() = object : DescribedPredicate<JavaClass>("is a state holder or service") {
        override fun test(input: JavaClass): Boolean = isStateHolderLike(input) || isServiceLike(input)
    }

    private fun doNotCallStateHolderConstructors() =
        object : ArchCondition<JavaClass>("not call constructors of state holders") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                item.constructorCallsFromSelf
                    .filter { call -> isStateHolderLike(call.targetOwner) }
                    .forEach { call ->
                        events.add(
                            SimpleConditionEvent.violated(
                                call,
                                "${item.name} creates ${call.targetOwner.name}",
                            ),
                        )
                    }
            }
        }

    private data class ForbiddenDependency(val description: String, val predicate: DescribedPredicate<JavaClass>)
}
