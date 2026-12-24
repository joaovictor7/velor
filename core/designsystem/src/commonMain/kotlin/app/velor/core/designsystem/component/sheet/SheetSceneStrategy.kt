package app.velor.core.designsystem.component.sheet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope

/**
 * Shows the entry marked with [sheet] over the screen under it. The entry draws its own [AdaptiveSheet] and hands it
 * [LocalSheetExit], so it animates out after leaving the back stack. Alone in the stack it fills the screen.
 */
class SheetSceneStrategy<T : Any> : SceneStrategy<T> {

    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        val entry = entries.lastOrNull()?.takeIf { it.isSheet } ?: return null
        val below = entries.dropLast(1)
        return if (below.isEmpty()) null else SheetScene(entry, below)
    }

    companion object {
        internal object SheetKey : NavMetadataKey<Unit>

        fun sheet(): Map<String, Any> = metadata { put(SheetKey, Unit) }
    }
}

internal val NavEntry<*>.isSheet: Boolean get() = metadata[SheetSceneStrategy.Companion.SheetKey] != null

private class SheetScene<T : Any>(
    private val entry: NavEntry<T>,
    override val previousEntries: List<NavEntry<T>>,
) : OverlayScene<T> {
    private val exit = SheetExit()

    override val key: Any = entry.contentKey
    override val entries: List<NavEntry<T>> = listOf(entry)
    override val overlaidEntries: List<NavEntry<T>> = previousEntries
    override val content: @Composable () -> Unit = {
        CompositionLocalProvider(LocalSheetExit provides exit) { entry.Content() }
    }

    override suspend fun onRemove() = exit.hide()

    override fun equals(other: Any?) =
        other is SheetScene<*> && entry == other.entry && previousEntries == other.previousEntries

    override fun hashCode() = 31 * entry.hashCode() + previousEntries.hashCode()
}
