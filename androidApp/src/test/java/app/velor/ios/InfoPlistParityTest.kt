package app.velor.ios

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class InfoPlistParityTest {

    @Test
    fun `GIVEN the iOS plists WHEN comparing their keys THEN only the development networking keys differ`() {
        val dir = File(repositoryRoot(), "iosApp/iosApp")
        val release = topLevelKeys(File(dir, "Info.plist"))
        val develop = topLevelKeys(File(dir, "Info-Develop.plist"))

        assertTrue(release.isNotEmpty(), "no keys found in Info.plist")
        assertEquals(emptySet(), release - develop, "keys of Info.plist missing in Info-Develop.plist")
        assertEquals(DEVELOP_ONLY, develop - release, "keys that differ between the plists")
    }

    private fun repositoryRoot() = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").exists() }

    private fun topLevelKeys(file: File): Set<String> {
        var depth = 0
        val keys = mutableSetOf<String>()
        TOKEN.findAll(file.readText()).forEach { match ->
            val key = match.groupValues[3]
            when {
                key.isNotEmpty() -> if (depth == 1) keys += key
                match.groupValues[1] == "/" -> depth--
                match.value.endsWith("/>") -> Unit
                else -> depth++
            }
        }
        return keys
    }

    private companion object {
        val TOKEN = Regex("""<(/?)(dict|array)\s*/?>|<key>([^<]*)</key>""")
        val DEVELOP_ONLY = setOf("NSAppTransportSecurity", "NSLocalNetworkUsageDescription")
    }
}
