package app.velor.resources

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

internal class StringResourcesParityTest {

    @Test
    fun `GIVEN every module WHEN comparing the default and the portuguese strings THEN both have the same keys`() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .first { File(it, "settings.gradle.kts").exists() }
        val resourceDirs = root.walkTopDown()
            .onEnter { it.name != "build" && it.name != ".git" && it.name != ".gradle" }
            .filter { it.isDirectory && it.name == "composeResources" }
            .toList()
        assertTrue(resourceDirs.isNotEmpty(), "no composeResources found from $root")

        val mismatches = resourceDirs.mapNotNull { dir ->
            val english = keysOf(File(dir, "values/strings.xml"))
            val portuguese = keysOf(File(dir, "values-pt/strings.xml"))
            val missing = (english - portuguese).map { "pt: $it" } + (portuguese - english).map { "en: $it" }
            if (missing.isEmpty()) null else "${dir.relativeTo(root)} -> ${missing.sorted()}"
        }

        assertTrue(mismatches.isEmpty(), "keys missing in one language:\n${mismatches.joinToString("\n")}")
    }

    private fun keysOf(file: File): Set<String> =
        if (file.exists()) NAME.findAll(file.readText()).map { it.groupValues[1] }.toSet() else emptySet()

    private companion object {
        val NAME = Regex("""<(?:string|plurals|string-array)\s+name="([^"]+)"""")
    }
}
