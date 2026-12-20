package com.github.korurg.architecture

import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import kotlin.test.Test

class RepositoryArchitectureTest {

    @Test
    fun `repositories reside in database`() {
        classes()
            .that(repositoryClasses())
            .should()
            .resideInAPackage("$ROOT_PACKAGE.database..")
            .check(productionClasses)
    }

    @Test
    fun `repositories have only allowed dependencies`() {
        classes()
            .that(repositoryClasses())
            .should(dependOnlyOnAllowedRepositoryClasses())
            .check(productionClasses)
    }

    @Test
    fun `repositories do not use unstructured concurrency`() {
        classes()
            .that(repositoryClasses())
            .should(noUnstructuredConcurrency())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `repositories do not depend on other repositories`() {
        noClasses()
            .that(repositoryClasses())
            .should()
            .dependOnClassesThat()
            .haveSimpleNameEndingWith("Repository")
            .check(productionClasses)
    }

    @Test
    fun `only services and di depend on repositories`() {
        classes()
            .that(repositoryClasses())
            .should()
            .onlyHaveDependentClassesThat(serviceOrDiClass())
            .check(productionClasses)
    }

    @Test
    fun `database does not depend on features or infrastructure`() {
        noClasses()
            .that()
            .resideInAPackage("$ROOT_PACKAGE.database..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "$ROOT_PACKAGE.feature..",
                "$ROOT_PACKAGE.ui..",
                "$ROOT_PACKAGE.configuration..",
                "$ROOT_PACKAGE.logging..",
                "org.koin..",
            )
            .check(productionClasses)
    }

    private fun dependOnlyOnAllowedRepositoryClasses() =
        object : ArchCondition<JavaClass>("depend only on database, shared, jimmer, kotlin and java classes") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                item.directDependenciesFromSelf
                    .map { it.targetClass }
                    .distinct()
                    .filter { target -> !isCompilerInjectedAnnotation(target) }
                    .filterNot { isAllowedRepositoryTarget(it) }
                    .forEach { target ->
                        events.add(
                            SimpleConditionEvent.violated(
                                item,
                                "${item.name} depends on forbidden class ${target.name}",
                            ),
                        )
                    }
            }

            private fun isAllowedRepositoryTarget(target: JavaClass): Boolean {
                val packageName = target.packageName
                return packageName == "$ROOT_PACKAGE.database" ||
                    packageName.startsWith("$ROOT_PACKAGE.database.") ||
                    packageName == "$ROOT_PACKAGE.shared" ||
                    packageName.startsWith("$ROOT_PACKAGE.shared.") ||
                    packageName.startsWith("org.babyfish.jimmer.") ||
                    packageName == "io.github.oshai.kotlinlogging" ||
                    packageName.startsWith("io.github.oshai.kotlinlogging.") ||
                    packageName.startsWith("java.") ||
                    packageName.startsWith("kotlin.") ||
                    packageName.startsWith("kotlinx.") ||
                    packageName == "java" ||
                    packageName == "kotlin"
            }
        }

    private fun serviceOrDiClass() = object : DescribedPredicate<JavaClass>("is a service or a DI class") {
        override fun test(input: JavaClass): Boolean = isServiceLike(input) || isDiPackage(input.packageName)
    }
}
