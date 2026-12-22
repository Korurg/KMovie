import dev.detekt.gradle.Detekt
import dev.detekt.gradle.DetektCreateBaselineTask
import org.cyclonedx.gradle.CyclonedxAggregateTask
import org.cyclonedx.gradle.CyclonedxDirectTask
import org.cyclonedx.model.Component
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFile
import org.gradle.api.tasks.TaskProvider
import org.gradle.jvm.tasks.Jar
import java.util.jar.Attributes
import java.util.jar.JarFile

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.cyclonedx)
}

val appVersionProperty = providers.gradleProperty("appVersion")
val appVersion = appVersionProperty.orNull ?: "1.0-SNAPSHOT"
if (appVersionProperty.isPresent && !Regex("""^\d+\.\d+\.\d+$""").matches(appVersion)) {
    throw GradleException("appVersion must be MAJOR.MINOR.PATCH, got '$appVersion'")
}

group = "com.github.korurg"
version = appVersion

repositories {
    google()
    mavenCentral()
}

val skikoVersion = libs.versions.skiko.get()

val launcherSourceSet = sourceSets.create("launcher") {
    java.srcDir("src/launcher/java")
    resources.setSrcDirs(emptyList<String>())
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.serialization.kotlinx.xml)
    implementation(compose.desktop.currentOs)
    // Compose Desktop brings only the current OS Skiko runtime; the nightly uber JAR
    // must run on every supported desktop OS, so include all native runtimes.
    runtimeOnly("org.jetbrains.skiko:skiko-awt-runtime-linux-x64:$skikoVersion")
    runtimeOnly("org.jetbrains.skiko:skiko-awt-runtime-linux-arm64:$skikoVersion")
    runtimeOnly("org.jetbrains.skiko:skiko-awt-runtime-macos-x64:$skikoVersion")
    runtimeOnly("org.jetbrains.skiko:skiko-awt-runtime-macos-arm64:$skikoVersion")
    runtimeOnly("org.jetbrains.skiko:skiko-awt-runtime-windows-x64:$skikoVersion")
    runtimeOnly("org.jetbrains.skiko:skiko-awt-runtime-windows-arm64:$skikoVersion")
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
    implementation(libs.jul.to.slf4j)
    implementation(libs.logback.classic)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    ksp(libs.jimmer.ksp)
    kspTest(libs.jimmer.ksp)
    testImplementation(kotlin("test"))
    testImplementation(libs.archunit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    // Table-driven parser tests: a failure names the row that broke.
    testImplementation("org.junit.jupiter:junit-jupiter-params:5.11.4")
    testImplementation(launcherSourceSet.output)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    jvmToolchain(25)
    compilerOptions {
        // The two warnings that survived review (a lost safe call and a useless Elvis)
        // were invisible among the noise; a warning is now a build failure.
        allWarningsAsErrors.set(true)
    }
}

compose.desktop {
    application {
        mainClass = "com.github.korurg.MainKt"
    }
}

// The SBOM describes the shipped application, not tests or build-script dependencies.
tasks.named<CyclonedxDirectTask>("cyclonedxDirectBom") {
    includeConfigs = listOf("runtimeClasspath")
    projectType = Component.Type.APPLICATION
    xmlOutput.convention(null as RegularFile?)
}

tasks.named<CyclonedxAggregateTask>("cyclonedxBom") {
    projectType = Component.Type.APPLICATION
    xmlOutput.convention(null as RegularFile?)
}

val packageLauncherJar = tasks.register<Jar>("packageLauncherJar") {
    group = "distribution"
    description = "Builds the stable kmovie.jar bootstrap launcher."
    archiveFileName.set("kmovie.jar")
    destinationDirectory.set(layout.buildDirectory.dir("compose/launcher"))
    from(launcherSourceSet.output)
    manifest {
        attributes(
            Attributes.Name.MAIN_CLASS.toString() to "com.github.korurg.launcher.KmovieLauncher",
        )
    }
}

val verifyLauncherJar = tasks.register("verifyLauncherJar") {
    group = "verification"
    description = "Checks that kmovie.jar contains only the bootstrap launcher."
    dependsOn(packageLauncherJar)
    val launcherJar = packageLauncherJar.flatMap { it.archiveFile }
    inputs.file(launcherJar)
    doLast {
        val jarFile = launcherJar.get().asFile
        JarFile(jarFile).use { jar ->
            val mainClass = jar.manifest?.mainAttributes?.getValue(Attributes.Name.MAIN_CLASS)
            check(mainClass == "com.github.korurg.launcher.KmovieLauncher") {
                "Unexpected Main-Class in ${jarFile.name}: $mainClass"
            }
            val classes = jar.entries().asSequence()
                .map { it.name }
                .filter { it.endsWith(".class") }
                .toList()
            check(classes == listOf("com/github/korurg/launcher/KmovieLauncher.class")) {
                "Unexpected classes in ${jarFile.name}: $classes"
            }
        }
    }
}

val verifyUniversalUberJar = tasks.register("verifyUniversalUberJar") {
    group = "verification"
    description = "Checks that the uber JAR has the launcher, version and Skiko native runtimes."
    dependsOn("packageUberJarForCurrentOS")
}

afterEvaluate {
    val universalUberJarTask = tasks.named<Jar>("packageUberJarForCurrentOS")
    universalUberJarTask.configure {
        manifest {
            attributes(
                Attributes.Name.MAIN_CLASS.toString() to "com.github.korurg.MainKt",
                Attributes.Name.IMPLEMENTATION_VERSION.toString() to appVersion,
            )
        }
    }
    val universalUberJar = universalUberJarTask.flatMap { it.archiveFile }
    verifyUniversalUberJar.configure {
        inputs.file(universalUberJar)
        inputs.property("implementationVersion", appVersion)
        doLast {
            val jarFile = universalUberJar.get().asFile
            val requiredNativeLibs = listOf(
                "libskiko-linux-x64.so",
                "libskiko-linux-arm64.so",
                "libskiko-macos-x64.dylib",
                "libskiko-macos-arm64.dylib",
                "skiko-windows-x64.dll",
                "skiko-windows-arm64.dll",
            )
            JarFile(jarFile).use { jar ->
                val mainClass = jar.manifest?.mainAttributes?.getValue(Attributes.Name.MAIN_CLASS)
                check(mainClass == "com.github.korurg.MainKt") {
                    "Unexpected Main-Class in ${jarFile.name}: $mainClass"
                }
                val implementationVersion =
                    jar.manifest?.mainAttributes?.getValue(Attributes.Name.IMPLEMENTATION_VERSION)
                check(implementationVersion == appVersion) {
                    "Unexpected Implementation-Version in ${jarFile.name}: " +
                        "$implementationVersion (expected $appVersion)"
                }
                val missing = requiredNativeLibs.filter { jar.getEntry(it) == null }
                check(missing.isEmpty()) {
                    "Uber JAR ${jarFile.name} is missing native runtimes: ${missing.joinToString()}"
                }
            }
        }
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

// A hanging test must fail instead of holding the whole build until it is killed by hand.
tasks.withType<Test>().configureEach {
    systemProperty("junit.jupiter.execution.timeout.default", "120 s")
}

// Unit and integration tests share one source set, so the split is by package.
// This keeps fast feedback free of SQLite/Liquibase and the real Koin graph.
tasks.register<Test>("unitTest") {
    description = "Runs unit tests (com.github.korurg.unit.*)."
    group = "verification"
    useJUnitPlatform { excludeTags("live") }
    filter { includeTestsMatching("com.github.korurg.unit.*") }
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
}

tasks.register<Test>("integrationTest") {
    description = "Runs integration tests (com.github.korurg.integration.*)."
    group = "verification"
    useJUnitPlatform { excludeTags("live") }
    filter { includeTestsMatching("com.github.korurg.integration.*") }
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
}

// Tests that hit the network; run by hand when a real connection is available.
tasks.register<Test>("liveTest") {
    description = "Runs the tests tagged 'live' (they need network access)."
    group = "verification"
    useJUnitPlatform { includeTags("live") }
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
}
