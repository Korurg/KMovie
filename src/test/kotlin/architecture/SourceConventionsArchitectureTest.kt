package com.github.korurg.architecture

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class SourceConventionsArchitectureTest {

    private val root = File("src/main/kotlin")
    private val testRoot = File("src/test/kotlin")

    private fun kotlinFiles(): List<File> = root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    private fun kotlinFilesFor(baseRoot: File): List<File> =
        baseRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    private fun packageOf(file: File): String = file.readLines()
        .firstOrNull { it.startsWith("package ") }
        ?.removePrefix("package ")
        ?.trim()
        .orEmpty()

    private fun featureRootDirectories(): List<File> =
        root.resolve("feature").listFiles().orEmpty().filter { it.isDirectory }

    private fun diDirectories(): List<File> = buildList {
        val rootDi = root.resolve("di")
        if (rootDi.isDirectory) add(rootDi)
        featureRootDirectories().map { it.resolve("di") }.filter { it.isDirectory }.forEach { add(it) }
    }

    private fun moduleFunctionsIn(diDir: File): List<String> = diDir
        .listFiles { file -> file.isFile && file.extension == "kt" }
        .orEmpty()
        .flatMap { file -> moduleRegex.findAll(file.readText()).map { it.groupValues[1] } }

    private fun rootAssemblyText(): String {
        val rootFiles = root.listFiles { file -> file.isFile && file.extension == "kt" }.orEmpty().toList()
        val diFiles = root.resolve("di")
            .takeIf { it.isDirectory }
            ?.walkTopDown()
            ?.filter { it.isFile && it.extension == "kt" }
            ?.toList()
            .orEmpty()
        return (rootFiles + diFiles).joinToString("\n") { it.readText() }
    }

    @Test
    fun `each file declares at most one top-level type`() {
        val violations = kotlinFiles().flatMap { file ->
            val count = file.readLines().count { topLevelType.containsMatchIn(it) }
            if (count > 1) listOf("${file.path} declares $count top-level types") else emptyList()
        }
        assertTrue(violations.isEmpty(), "one type per file violated: $violations")
    }

    @Test
    fun `package matches directory`() {
        val violations = packageMismatches(root)
        assertTrue(violations.isEmpty(), "package/directory mismatch: $violations")
    }

    @Test
    fun `test package matches directory`() {
        val violations = packageMismatches(testRoot)
        assertTrue(violations.isEmpty(), "test package/directory mismatch: $violations")
    }

    private fun packageMismatches(baseRoot: File): List<String> = kotlinFilesFor(baseRoot).mapNotNull { file ->
        val relativeDir = file.parentFile.relativeTo(baseRoot).path
        val expected = if (relativeDir.isEmpty()) {
            ROOT_PACKAGE
        } else {
            "$ROOT_PACKAGE.${relativeDir.replace(File.separatorChar, '.')}"
        }
        val actual = packageOf(file)
        if (actual != expected) "${file.path}: expected $expected, got $actual" else null
    }

    @Test
    fun `file name matches its top-level type`() {
        val violations = kotlinFiles().mapNotNull { file ->
            val declared = file.readLines().firstNotNullOfOrNull { line ->
                topLevelTypeName.find(line)?.groupValues?.get(1)
            }
            if (declared != null && declared != file.nameWithoutExtension) {
                "${file.path}: declares $declared"
            } else {
                null
            }
        }
        assertTrue(violations.isEmpty(), "file name/type mismatch: $violations")
    }

    @Test
    fun `di directories contain only module files`() {
        val violations = kotlinFiles().filter { file ->
            file.parentFile.relativeTo(root).path.split(File.separatorChar).contains("di")
        }.filter { !it.name.endsWith("Module.kt") }.map { it.path }
        assertTrue(violations.isEmpty(), "non-module files in di: $violations")
    }

    @Test
    fun `koin modules are registered in root assembly`() {
        val moduleFunctions = diDirectories().flatMap { diDir ->
            moduleFunctionsIn(diDir).map { function -> diDir to function }
        }
        val assemblyText = rootAssemblyText()
        val unregistered = moduleFunctions
            .filter { (_, function) -> !assemblyText.contains("$function(") }
            .map { (dir, function) -> "${dir.path}: $function" }
        assertTrue(unregistered.isEmpty(), "modules not registered in root assembly: $unregistered")
    }

    @Test
    fun `features with state holders have a koin module`() {
        val missing = featureRootDirectories().mapNotNull { featureDir ->
            val hasStateHolder = featureDir.walkTopDown().any { file ->
                file.isFile && file.extension == "kt" && file.name.endsWith("StateHolder.kt")
            }
            if (!hasStateHolder) return@mapNotNull null
            val diDir = featureDir.resolve("di")
            val hasModule = diDir.isDirectory && moduleFunctionsIn(diDir).isNotEmpty()
            if (hasModule) null else featureDir.name
        }
        assertTrue(missing.isEmpty(), "features with state holders without koin module: $missing")
    }

    @Test
    fun `feature roots contain only service files`() {
        val violations = featureRootDirectories().flatMap { featureDir ->
            featureDir.listFiles()
                .orEmpty()
                .filter { it.isFile && it.extension == "kt" }
                .filterNot { it.name.endsWith("Service.kt") }
                .map { it.path }
        }
        assertTrue(violations.isEmpty(), "non-service files in feature roots: $violations")
    }

    @Test
    fun `no generic utility directories or files`() {
        val badDirectories = root.walkTopDown()
            .filter { it.isDirectory && it.name in setOf("utils", "helpers", "common") }
            .map { it.path }
            .toList()
        val badFiles = kotlinFiles()
            .filter { it.name in setOf("Utils.kt", "Helpers.kt", "Constants.kt", "Extensions.kt") }
            .map { it.path }
        assertTrue(
            badDirectories.isEmpty() && badFiles.isEmpty(),
            "generic utility names are forbidden: directories=$badDirectories files=$badFiles",
        )
    }

    private companion object {
        const val MODIFIERS =
            "(?:public|internal|private|expect|actual|abstract|open|sealed|data|value|inline|enum|annotation|inner)"
        val topLevelType = Regex(
            """^(?:fun\s+)?(?:(?:$MODIFIERS)\s+)*(?:class|interface|object)\s+\w+""",
        )
        val topLevelTypeName = Regex(
            """^(?:fun\s+)?(?:(?:$MODIFIERS)\s+)*(?:class|interface|object)\s+(\w+)""",
        )
        val moduleRegex = Regex("""fun\s+(\w*Module)\s*\(""")
    }
}
