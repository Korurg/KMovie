package com.github.korurg.architecture

import com.github.korurg.feature.episodes.fixture.EpisodesForbiddenFixtureService
import com.github.korurg.feature.library.domain.LibraryFixtureDomain
import com.github.korurg.feature.library.fixture.LibraryCycleFixtureService
import com.github.korurg.feature.library.fixture.LibraryFixtureService
import com.github.korurg.feature.title.domain.TitleForbiddenDomain
import com.github.korurg.feature.title.exception.TitleForbiddenExceptionFixture
import com.github.korurg.feature.title.fixture.TitleAllowedFixtureService
import com.github.korurg.feature.title.fixture.TitleCycleFixtureService
import com.github.korurg.feature.title.mapper.TitleAllowedFixtureMapper
import com.github.korurg.feature.title.mapper.TitleForbiddenMapperFixture
import com.github.korurg.feature.title.ui.TitleForbiddenStateHolder
import com.github.korurg.feature.title.ui.TitleForbiddenUiFixture
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices
import kotlin.test.Test
import kotlin.test.assertFailsWith

class OrchestratorDependencyArchitectureTest {

    private val fixtureClasses by lazy {
        ClassFileImporter().importClasses(
            TitleAllowedFixtureService::class.java,
            TitleAllowedFixtureMapper::class.java,
            EpisodesForbiddenFixtureService::class.java,
            TitleForbiddenMapperFixture::class.java,
            TitleForbiddenUiFixture::class.java,
            TitleForbiddenStateHolder::class.java,
            TitleForbiddenDomain::class.java,
            TitleForbiddenExceptionFixture::class.java,
            LibraryFixtureService::class.java,
            LibraryFixtureDomain::class.java,
            TitleCycleFixtureService::class.java,
            LibraryCycleFixtureService::class.java,
        )
    }

    private val uiFixtureClasses by lazy {
        ClassFileImporter().importPackages(
            "$ROOT_PACKAGE.feature.home.ui",
            "$ROOT_PACKAGE.feature.search.ui",
            "$ROOT_PACKAGE.feature.search.domain",
            "$ROOT_PACKAGE.feature.episodes.ui",
            "$ROOT_PACKAGE.feature.library.fixture",
        )
    }

    @Test
    fun `orchestrator service and mapper may depend on another product feature`() {
        classes()
            .that()
            .haveSimpleNameStartingWith("TitleAllowedFixture")
            .should(dependOnOtherFeaturesOnlyByAllowedBoundary())
            .check(fixtureClasses)
    }

    @Test
    fun `non orchestrator, mapper, ui, state holder, domain and exception cannot cross product features`() {
        val forbidden = listOf(
            EpisodesForbiddenFixtureService::class.java,
            TitleForbiddenMapperFixture::class.java,
            TitleForbiddenUiFixture::class.java,
            TitleForbiddenStateHolder::class.java,
            TitleForbiddenDomain::class.java,
            TitleForbiddenExceptionFixture::class.java,
        )
        forbidden.forEach { type ->
            assertFailsWith<AssertionError>("${type.simpleName} must be rejected") {
                classes()
                    .that()
                    .haveSimpleName(type.simpleName)
                    .should(dependOnOtherFeaturesOnlyByAllowedBoundary())
                    .check(fixtureClasses)
            }
        }
    }

    @Test
    fun `orchestrator entry point may compose public hosts and domain`() {
        classes()
            .that()
            .haveSimpleNameStartingWith("HomeAllowedFixture")
            .should(dependOnOtherFeaturesOnlyByAllowedBoundary())
            .check(uiFixtureClasses)
        classes()
            .that()
            .haveSimpleNameStartingWith("HomeAllowedFixture")
            .should(uiDependsOnlyOnOwnFeature())
            .check(uiFixtureClasses)
    }

    @Test
    fun `entry points cannot cross into other products beyond public hosts and domain`() {
        val forbidden = listOf(
            "HomeForbiddenInternalFixturePageKt",
            "HomeForbiddenStateHolderFixturePageKt",
            "HomeForbiddenServiceFixturePageKt",
            "EpisodesForbiddenFixturePageKt",
        )
        forbidden.forEach { name ->
            assertFailsWith<AssertionError>("$name must be rejected by feature boundaries") {
                classes()
                    .that()
                    .haveSimpleName(name)
                    .should(dependOnOtherFeaturesOnlyByAllowedBoundary())
                    .check(uiFixtureClasses)
            }
            assertFailsWith<AssertionError>("$name must be rejected by UI boundaries") {
                classes()
                    .that()
                    .haveSimpleName(name)
                    .should(uiDependsOnlyOnOwnFeature())
                    .check(uiFixtureClasses)
            }
        }
    }

    @Test
    fun `orchestrator cycles are rejected`() {
        val cycleClasses = ClassFileImporter().importClasses(
            TitleCycleFixtureService::class.java,
            LibraryCycleFixtureService::class.java,
        )
        assertFailsWith<AssertionError> {
            slices()
                .matching("$ROOT_PACKAGE.feature.(*)..")
                .should()
                .beFreeOfCycles()
                .check(cycleClasses)
        }
    }
}
