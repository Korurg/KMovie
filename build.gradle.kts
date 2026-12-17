import dev.detekt.gradle.Detekt
import dev.detekt.gradle.DetektCreateBaselineTask
import org.gradle.api.tasks.TaskProvider

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

group = "com.github.korurg"
version = "1.0-SNAPSHOT"

repositories {
    google()
    mavenCentral()
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(compose.desktop.currentOs)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.koin.core)
    implementation(libs.koin.compose)
    implementation(libs.jimmer.sql.kotlin)
    // Jimmer's runtime serializes entities with Jackson; the annotation jar alone is
    // not enough.
    implementation(libs.jackson.annotations)
    implementation(libs.jackson.module.kotlin)
    implementation(libs.hikari)
    implementation(libs.sqlite.jdbc)
    implementation(libs.liquibase.core)
    implementation(libs.kotlin.logging)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    runtimeOnly(libs.logback.classic)
    ksp(libs.jimmer.ksp)
    kspTest(libs.jimmer.ksp)
    testImplementation(kotlin("test"))
    // Table-driven parser tests: a failure names the row that broke.
    testImplementation("org.junit.jupiter:junit-jupiter-params:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    jvmToolchain(26)
    compilerOptions {
        // The two warnings that survived review (a lost safe call and a useless Elvis)
        // were invisible among the noise; a warning is now a build failure.
        allWarningsAsErrors.set(true)
    }
}

compose.desktop {
    application {
        mainClass = "com.github.korurg.Main"
    }
}

// Static analysis and formatting are enforced, not left to habit: the review found
// wildcard imports and fully-qualified names creeping back.
//
// ktlint owns formatting and naming (`./gradlew ktlintFormat` fixes, `ktlintCheck`
// fails); detekt runs static analysis. Their settings are aligned in `.editorconfig`
// and `config/detekt/detekt.yml`.
detekt {
    config.setFrom("config/detekt/detekt.yml")
    baseline = file("config/detekt/baseline.xml")
    buildUponDefaultConfig = true
    parallel = true
}

tasks.withType<Detekt>().configureEach {
    // Jimmer/KSP generates sources under build/; they are not ours to analyze.
    exclude { element -> element.file.invariantSeparatorsPath.contains("/build/generated/") }
}

tasks.withType<DetektCreateBaselineTask>().configureEach {
    exclude { element -> element.file.invariantSeparatorsPath.contains("/build/generated/") }
}

tasks.named("check").configure {
    // Type resolution is required for UnnecessaryFullyQualifiedName and other type-aware rules.
    dependsOn("detektMain", "detektTest")
    setDependsOn(
        dependsOn.filterNot { dependency ->
            dependency is TaskProvider<*> && dependency.name == "detekt"
        },
    )
}

val ktlintToolVersion = libs.versions.ktlint.tool.get()

ktlint {
    version.set(ktlintToolVersion)
    filter {
        // Jimmer/KSP generates sources under build/; they are not ours to format.
        exclude { element -> element.file.invariantSeparatorsPath.contains("/build/generated/") }
    }
}

tasks.test {
    useJUnitPlatform {
        // Live tests leave the machine; they run from the explicit `liveTest` task only.
        excludeTags("live")
    }
}

// Tests that hit the network; run by hand when a real connection is available.
tasks.register<Test>("liveTest") {
    description = "Runs the tests tagged 'live' (they need network access)."
    group = "verification"
    useJUnitPlatform { includeTags("live") }
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
}
