package com.github.korurg.architecture

import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices
import kotlin.test.Test

class FeaturePackageArchitectureTest {

    @Test
    fun `features are free of cycles`() {
        slices()
            .matching("$ROOT_PACKAGE.feature.(*)..")
            .should()
            .beFreeOfCycles()
            .check(productionClasses)
    }

    @Test
    fun `features do not depend on jimmer`() {
        classes()
            .that()
            .resideInAPackage("$ROOT_PACKAGE.feature..")
            .should(notDependOnJimmerOutsideDi())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `feature ui depends only on its own feature`() {
        classes()
            .that()
            .resideInAPackage("$ROOT_PACKAGE.feature.*.ui..")
            .should(uiDependsOnlyOnOwnFeature())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `feature dependencies follow allowed boundaries`() {
        classes()
            .that()
            .resideInAPackage("$ROOT_PACKAGE.feature..")
            .should(dependOnOtherFeaturesOnlyByAllowedBoundary())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `shell depends only on public feature entry points and domain models`() {
        classes()
            .that()
            .resideInAPackage("$ROOT_PACKAGE.ui.shell..")
            .should(shellUsesOnlyPublicFeatureApi())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `features do not depend on shell`() {
        noClasses()
            .that()
            .resideInAPackage("$ROOT_PACKAGE.feature..")
            .should()
            .dependOnClassesThat(shellOrMainWindow())
            .check(productionClasses)
    }

    @Test
    fun `features only use database repositories and domain records`() {
        classes()
            .that()
            .resideInAPackage("$ROOT_PACKAGE.feature..")
            .should(dependOnDatabaseOnlyThroughRepositoriesAndDomain())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    private fun notDependOnJimmerOutsideDi() =
        object : ArchCondition<JavaClass>("not depend on jimmer outside DI modules") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                if (isDiPackage(item.packageName)) return
                item.directDependenciesFromSelf
                    .map { it.targetClass }
                    .distinct()
                    .filter { it.packageName.startsWith("org.babyfish.jimmer.") }
                    .forEach { target ->
                        events.add(
                            SimpleConditionEvent.violated(
                                item,
                                "${item.name} depends on jimmer class ${target.name}",
                            ),
                        )
                    }
            }
        }

    private fun uiDependsOnlyOnOwnFeature() =
        object : ArchCondition<JavaClass>("depend only on classes from the same feature") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                val sourceFeature = featureName(item.packageName) ?: return
                item.directDependenciesFromSelf
                    .map { it.targetClass }
                    .distinct()
                    .filter { target -> featureName(target.packageName)?.let { it != sourceFeature } == true }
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

    private fun dependOnOtherFeaturesOnlyByAllowedBoundary() =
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
                                        "allowed: service -> service/domain, mapper/domain -> domain",
                                ),
                            )
                        }
                    }
            }
        }

    private fun shellUsesOnlyPublicFeatureApi() =
        object : ArchCondition<JavaClass>("depend only on public feature entry points, domain or allowed services") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                val isShellHolder = isStateHolderLike(item) ||
                    (!isTopLevelClass(item) && topLevelSimpleName(item).endsWith("StateHolder"))
                item.directDependenciesFromSelf
                    .map { it.targetClass }
                    .distinct()
                    .filter { featureName(it.packageName) != null }
                    .forEach { target ->
                        val allowed = if (isShellHolder) {
                            isShellAllowedService(target) || isFeatureDomain(target.packageName)
                        } else {
                            isPublicFeatureEntryPoint(target) ||
                                isPublicSettingsMenu(target) ||
                                isFeatureDomain(target.packageName)
                        }
                        if (!allowed) {
                            events.add(
                                SimpleConditionEvent.violated(
                                    item,
                                    "${item.name} depends on non-public feature class ${target.name}",
                                ),
                            )
                        }
                    }
            }
        }

    private fun shellOrMainWindow() = object : DescribedPredicate<JavaClass>("is shell or MainWindow") {
        override fun test(input: JavaClass): Boolean = isShellPackage(input.packageName) ||
            input.name == "$ROOT_PACKAGE.ui.MainWindowKt"
    }

    private fun dependOnDatabaseOnlyThroughRepositoriesAndDomain() =
        object : ArchCondition<JavaClass>("depend on database only through repositories and domain records") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                if (isDiPackage(item.packageName)) return
                item.directDependenciesFromSelf
                    .map { it.targetClass }
                    .distinct()
                    .filter { target ->
                        target.packageName == "$ROOT_PACKAGE.database" ||
                            target.packageName.startsWith("$ROOT_PACKAGE.database.")
                    }
                    .filterNot { target ->
                        target.packageName.startsWith("$ROOT_PACKAGE.database.domain") ||
                            isRepositoryLike(target)
                    }
                    .forEach { target ->
                        events.add(
                            SimpleConditionEvent.violated(
                                item,
                                "${item.name} depends on database internal ${target.name}",
                            ),
                        )
                    }
            }
        }
}
