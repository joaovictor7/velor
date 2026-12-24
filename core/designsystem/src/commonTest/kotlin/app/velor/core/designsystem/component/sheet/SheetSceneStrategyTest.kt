package app.velor.core.designsystem.component.sheet

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.SceneStrategyScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class SheetSceneStrategyTest {

    private val strategy = SheetSceneStrategy<String>()

    private val home = entry("home")
    private val detail = entry("detail", SheetSceneStrategy.sheet())

    @Test
    fun `GIVEN a sheet entry on top WHEN calculating the scene THEN it overlays the entries below`() {
        val scene = assertIs<OverlayScene<String>>(sceneOf(home, detail))

        assertEquals(listOf(detail), scene.entries)
        assertEquals(listOf(home), scene.overlaidEntries)
        assertEquals(listOf(home), scene.previousEntries)
        assertEquals(detail.contentKey, scene.key)
    }

    @Test
    fun `GIVEN the same stack WHEN calculating the scene twice THEN the scenes are equal`() {
        assertEquals(sceneOf(home, detail), sceneOf(home, detail))
        assertEquals(sceneOf(home, detail).hashCode(), sceneOf(home, detail).hashCode())
    }

    @Test
    fun `GIVEN a screen on top of a sheet entry WHEN calculating the scene THEN no sheet is shown`() {
        assertNull(sceneOf(home, detail, entry("edit")))
    }

    @Test
    fun `GIVEN only the sheet entry WHEN calculating the scene THEN it is left as a screen`() {
        assertNull(sceneOf(detail))
    }

    private fun entry(name: String, metadata: Map<String, Any> = emptyMap()) =
        NavEntry(key = name, metadata = metadata) {}

    private fun sceneOf(vararg entries: NavEntry<String>) =
        with(strategy) { SceneStrategyScope<String>().calculateScene(entries.toList()) }
}
