package com.github.korurg.architecture

import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.JavaModifier
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import kotlin.test.Test
import kotlin.test.assertTrue

class StateHolderArchitectureTest {

    @Test
    fun `ui states and state holders reside in feature ui or shell`() {
        classes()
            .that()
            .haveNameMatching(".*(UiState|StateHolder)$")
            .should()
            .resideInAnyPackage("$ROOT_PACKAGE.feature.*.ui..", "$ROOT_PACKAGE.ui.shell..")
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `screen states are named ui state`() {
        classes()
            .that()
            .resideInAnyPackage("$ROOT_PACKAGE.feature.*.ui..", "$ROOT_PACKAGE.ui.shell..")
            .should(haveOnlyUiStateOrNonStateNames())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `state holders expose stateflow of own ui state`() {
        classes()
            .that()
            .haveSimpleNameEndingWith("StateHolder")
            .should(holdAndExposeUiState())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `state holders accept only own services and scope`() {
        classes()
            .that()
            .haveSimpleNameEndingWith("StateHolder")
            .should(acceptOnlyAllowedCollaborators())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `state holders do not depend on other features`() {
        classes()
            .that(stateHolderClasses())
            .should(notDependOnOtherFeatures())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `state holders do not depend on repositories or database`() {
        noClasses()
            .that(stateHolderClasses())
            .should()
            .dependOnClassesThat(repositoryOrDatabaseClass())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `state holders do not depend on koin or di`() {
        noClasses()
            .that(stateHolderClasses())
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "org.koin..",
                "$ROOT_PACKAGE.di..",
                "$ROOT_PACKAGE.feature.*.di..",
            )
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `state holders do not depend on compose`() {
        noClasses()
            .that(stateHolderClasses())
            .should()
            .dependOnClassesThat(composeClass())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `state holders do not depend on network or process clients`() {
        noClasses()
            .that(stateHolderClasses())
            .should()
            .dependOnClassesThat(networkOrProcessClient())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `state holders do not use unstructured concurrency`() {
        classes()
            .that(stateHolderClasses())
            .should(noUnstructuredConcurrency())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `entry points with services or koin use a state holder`() {
        classes()
            .that(entryPointClasses())
            .should(haveStateHolderWhenUsingServices())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `shell has a state holder when shell entry point exists`() {
        if (productionClasses.none { isShellEntryPoint(it) }) return
        val hasShellHolder = productionClasses.any {
            isStateHolderLike(it) && isShellPackage(it.packageName)
        }
        assertTrue(hasShellHolder, "ui.shell has an entry point but no *StateHolder")
    }

    @Test
    fun `state holders do not depend on other state holders`() {
        noClasses()
            .that(stateHolderClasses())
            .should()
            .dependOnClassesThat()
            .haveSimpleNameEndingWith("StateHolder")
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `state holders are not composable`() {
        classes()
            .that()
            .haveSimpleNameEndingWith("StateHolder")
            .should(haveNoComposableMethods())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `ui states are immutable`() {
        classes()
            .that()
            .haveSimpleNameEndingWith("UiState")
            .should(beImmutable())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    @Test
    fun `ui states do not depend on services repositories or ui frameworks`() {
        noClasses()
            .that(uiStateClasses())
            .should()
            .dependOnClassesThat(forbiddenUiStateDependency())
            .allowEmptyShould(true)
            .check(productionClasses)
    }

    private fun haveStateHolderWhenUsingServices() = object : ArchCondition<JavaClass>(
        "have a state holder when the entry point uses services, database, config or koin",
    ) {
        override fun check(item: JavaClass, events: ConditionEvents) {
            val feature = featureName(item.packageName) ?: return
            val needsStateHolder = item.directDependenciesFromSelf
                .map { it.targetClass }
                .distinct()
                .any { target ->
                    isServiceLike(target) ||
                        isRepositoryLike(target) ||
                        isPackageOrChild(target.packageName, "$ROOT_PACKAGE.database") ||
                        isPackageOrChild(target.packageName, "$ROOT_PACKAGE.configuration") ||
                        target.packageName.startsWith("org.koin.")
                }
            if (!needsStateHolder) return
            val hasStateHolder = productionClasses.any { candidate ->
                isStateHolderLike(candidate) &&
                    isTopLevelClass(candidate) &&
                    isUiPackage(candidate.packageName) &&
                    featureName(candidate.packageName) == feature
            }
            if (!hasStateHolder) {
                events.add(
                    SimpleConditionEvent.violated(
                        item,
                        "${item.name} uses services/koin in feature $feature without a *StateHolder",
                    ),
                )
            }
        }
    }

    private fun haveOnlyUiStateOrNonStateNames() =
        object : ArchCondition<JavaClass>("not use State suffix for screen state") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                if (isSyntheticClass(item)) return
                val name = item.simpleName
                if (name.endsWith("State") && !name.endsWith("UiState")) {
                    events.add(
                        SimpleConditionEvent.violated(
                            item,
                            "${item.name} must be named *UiState or *StateHolder",
                        ),
                    )
                }
            }
        }

    private fun holdAndExposeUiState() = object : ArchCondition<JavaClass>("expose StateFlow of its own *UiState") {
        override fun check(item: JavaClass, events: ConditionEvents) {
            val sourceIsShell = isShellPackage(item.packageName)
            val sourceFeature = featureName(item.packageName)
            val holdsOwnUiState = item.directDependenciesFromSelf
                .map { it.targetClass }
                .any { target ->
                    target.simpleName.endsWith("UiState") &&
                        if (sourceIsShell) {
                            isShellPackage(target.packageName)
                        } else {
                            isUiPackage(target.packageName) &&
                                sourceFeature != null &&
                                featureName(target.packageName) == sourceFeature
                        }
                }
            if (!holdsOwnUiState) {
                events.add(
                    SimpleConditionEvent.violated(
                        item,
                        "${item.name} does not use any own *UiState class",
                    ),
                )
            }
            val exposesStateFlow = item.fields.any {
                it.rawType.isAssignableTo("kotlinx.coroutines.flow.StateFlow")
            } || item.methods.any {
                it.rawReturnType.isAssignableTo("kotlinx.coroutines.flow.StateFlow")
            }
            if (!exposesStateFlow) {
                events.add(
                    SimpleConditionEvent.violated(
                        item,
                        "${item.name} does not expose kotlinx.coroutines.flow.StateFlow",
                    ),
                )
            }
        }
    }

    private fun acceptOnlyAllowedCollaborators() =
        object : ArchCondition<JavaClass>("accept only allowed collaborators") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                val sourceFeature = featureName(item.packageName)
                val isShellHolder = isShellPackage(item.packageName)
                val isSettingsHolder = item.simpleName.contains("Settings")
                val constructors = item.constructors.filter { JavaModifier.SYNTHETIC !in it.modifiers }

                constructors.forEach { constructor ->
                    constructor.rawParameterTypes.forEach { parameter ->
                        val ownService = sourceFeature != null &&
                            isServiceLike(parameter) &&
                            featureName(parameter.packageName) == sourceFeature
                        val shellService = isShellHolder && isShellAllowedService(parameter)
                        val settingsInfra = isSettingsHolder &&
                            parameter.simpleName in setOf("ConfigurationService", "LoggingService")
                        val coroutineScope = parameter.simpleName in setOf(
                            "CoroutineScope",
                            "CoroutineDispatcher",
                            "AppCoroutineScope",
                        )
                        val allowedByFeature = ownService || shellService
                        val allowedByInfra = settingsInfra || coroutineScope
                        if (!allowedByFeature && !allowedByInfra) {
                            events.add(
                                SimpleConditionEvent.violated(
                                    constructor,
                                    "${constructor.fullName} accepts forbidden parameter ${parameter.name}",
                                ),
                            )
                        }
                    }
                }
            }
        }

    private fun notDependOnOtherFeatures() =
        object : ArchCondition<JavaClass>("not depend on forbidden classes from other features") {
            override fun check(item: JavaClass, events: ConditionEvents) {
                val sourceFeature = featureName(item.packageName)
                val isShellHolder = isShellPackage(item.packageName)
                item.directDependenciesFromSelf
                    .map { it.targetClass }
                    .distinct()
                    .filter { target ->
                        val targetFeature = featureName(target.packageName) ?: return@filter false
                        targetFeature != sourceFeature
                    }
                    .filterNot { target ->
                        isShellHolder && (isShellAllowedService(target) || isFeatureDomain(target.packageName))
                    }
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

    private fun haveNoComposableMethods() = object : ArchCondition<JavaClass>("not contain @Composable methods") {
        override fun check(item: JavaClass, events: ConditionEvents) {
            val composable = item.methods.filter { method ->
                method.annotations.any { it.rawType.name == "androidx.compose.runtime.Composable" }
            }
            if (composable.isNotEmpty()) {
                events.add(
                    SimpleConditionEvent.violated(
                        item,
                        "${item.name} contains @Composable methods: ${composable.joinToString { it.name }}",
                    ),
                )
            }
        }
    }

    private fun beImmutable() = object : ArchCondition<JavaClass>("be an immutable data holder") {
        override fun check(item: JavaClass, events: ConditionEvents) {
            val mutableFields = item.fields.filter { field ->
                JavaModifier.STATIC !in field.modifiers && JavaModifier.FINAL !in field.modifiers
            }
            val setters = item.methods.filter { method ->
                method.name.matches(Regex("set[A-Z].*")) && method.rawParameterTypes.size == 1
            }
            if (mutableFields.isNotEmpty()) {
                events.add(
                    SimpleConditionEvent.violated(
                        item,
                        "${item.name} has mutable fields: ${mutableFields.joinToString { it.name }}",
                    ),
                )
            }
            if (setters.isNotEmpty()) {
                events.add(
                    SimpleConditionEvent.violated(
                        item,
                        "${item.name} has setters: ${setters.joinToString { it.name }}",
                    ),
                )
            }
        }
    }

    private fun forbiddenUiStateDependency() =
        object : DescribedPredicate<JavaClass>("is a service, repository, framework or DI class") {
            override fun test(input: JavaClass): Boolean {
                val packageName = input.packageName
                val composeDependency = packageName.startsWith("androidx.compose.") &&
                    !isCompilerInjectedAnnotation(input) &&
                    !isAllowedComposeAnnotation(input)
                return isServiceLike(input) ||
                    isRepositoryLike(input) ||
                    isStateHolderLike(input) ||
                    isPackageOrChild(packageName, "$ROOT_PACKAGE.database") ||
                    isPackageOrChild(packageName, "$ROOT_PACKAGE.configuration") ||
                    packageName.startsWith("org.babyfish.jimmer.") ||
                    composeDependency ||
                    packageName.startsWith("org.koin.") ||
                    isPackageOrChild(packageName, "$ROOT_PACKAGE.di") ||
                    isDiPackage(packageName)
            }
        }
}
