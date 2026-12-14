plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.spotless)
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

/**
 * Formatting is enforced, not left to habit: the review found wildcard imports and
 * fully-qualified names creeping back. `./gradlew spotlessApply` fixes, `check` fails.
 */
spotless {
    kotlin {
        target("src/**/*.kt")
        ktlint(libs.versions.ktlint.get()).editorConfigOverride(
            mapOf(
                "ktlint_standard_no-wildcard-imports" to "enabled",
                "ktlint_standard_function-naming" to "disabled",
                "ktlint_standard_property-naming" to "disabled",
                "ktlint_standard_filename" to "disabled",
                "max_line_length" to "off",
            ),
        )
    }
    kotlinGradle {
        target("*.gradle.kts")
        ktlint(libs.versions.ktlint.get())
    }
}

tasks.test {
    useJUnitPlatform {
        // Live tests leave the machine; they run from the explicit `liveTest` task only.
        excludeTags("live")
    }
}

/** Tests that hit the network; run by hand when a real connection is available. */
tasks.register<Test>("liveTest") {
    description = "Runs the tests tagged 'live' (they need network access)."
    group = "verification"
    useJUnitPlatform { includeTags("live") }
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
}
