package app.velor.feature.root.presentation.state

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope

internal class RootTabSceneStrategy : SceneStrategy<NavKey> {

    override fun SceneStrategyScope<NavKey>.calculateScene(entries: List<NavEntry<NavKey>>): Scene<NavKey> =
        RootTabScene(entries.last())
}

private class RootTabScene(private val entry: NavEntry<NavKey>) : Scene<NavKey> {
    override val previousEntries: List<NavEntry<NavKey>> = emptyList()
    override val key: Any = entry.contentKey
    override val entries: List<NavEntry<NavKey>> = listOf(entry)
    override val content: @Composable () -> Unit = { entry.Content() }

    override fun equals(other: Any?) = other is RootTabScene && entry == other.entry

    override fun hashCode() = entry.hashCode()
}
