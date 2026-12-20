package com.github.korurg.architecture

import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import kotlin.test.Test

class ServiceArchitectureTest {

    @Test
    fun `services reside in feature`() {
        classes()
            .that(serviceClasses())
            .should()
            .resideInAnyPackage(
                "$ROOT_PACKAGE.feature..",
                "$ROOT_PACKAGE.configuration..",
                "$ROOT_PACKAGE.logging..",
            )
            .check(productionClasses)
    }

    @Test
    fun `services do not reside in ui`() {
        classes()
            .that()
            .resideInAPackage("$ROOT_PACKAGE.feature.*.ui..")
            .should(noServiceClassesInUi())
            .check(productionClasses)
    }

    private fun noServiceClassesInUi() = object : ArchCondition<JavaClass>("not contain service classes in ui") {
        override fun check(item: JavaClass, events: ConditionEvents) {
            if (isServiceLike(item)) {
                events.add(
                    SimpleConditionEvent.violated(
                        item,
                        "${item.name} is a service inside ui",
                    ),
                )
            }
        }
    }

    @Test
    fun `services do not depend on ui directly or transitively`() {
        noClasses()
            .that(serviceClasses())
            .should()
            .transitivelyDependOnClassesThat()
            .resideInAnyPackage("$ROOT_PACKAGE.feature.*.ui..", "$ROOT_PACKAGE.ui..")
            .check(productionClasses)
    }

    @Test
    fun `services do not depend on database details`() {
        noClasses()
            .that(serviceClasses())
            .should()
            .dependOnClassesThat(jimmerClass())
            .check(productionClasses)
    }

    @Test
    fun `services do not depend on di`() {
        noClasses()
            .that(serviceClasses())
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "$ROOT_PACKAGE.feature.*.di..",
                "$ROOT_PACKAGE.di..",
                "org.koin..",
            )
            .check(productionClasses)
    }

    @Test
    fun `services do not depend on state holders`() {
        noClasses()
            .that(serviceClasses())
            .should()
            .dependOnClassesThat(stateHolderClasses())
            .check(productionClasses)
    }

    @Test
    fun `services do not depend on compose`() {
        noClasses()
            .that(serviceClasses())
            .should()
            .dependOnClassesThat(composeClass())
            .check(productionClasses)
    }

    @Test
    fun `services do not use unstructured concurrency`() {
        classes()
            .that(serviceClasses())
            .should(noUnstructuredConcurrency())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `services do not depend on message keys`() {
        noClasses()
            .that(serviceClasses())
            .should()
            .dependOnClassesThat(messageKeyPredicate())
            .check(productionClasses)
    }

    private fun messageKeyPredicate() = object : DescribedPredicate<JavaClass>("is MessageKey or UiMessage") {
        override fun test(input: JavaClass): Boolean = input.simpleName in setOf("MessageKey", "UiMessage")
    }
}
