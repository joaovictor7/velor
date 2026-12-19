package app.velor.feature.root.presentation.state

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope

internal class RootTabSceneStrategy(
    private val navigator: RootTabNavigator,
    private val homeContentKey: Any,
) : SceneStrategy<NavKey> {

    override fun SceneStrategyScope<NavKey>.calculateScene(entries: List<NavEntry<NavKey>>): Scene<NavKey> {
        val previous = navigator.previousOf(entries) { it.contentKey == homeContentKey }
        return RootTabScene(entries.last(), previous)
    }
}

private class RootTabScene(
    private val entry: NavEntry<NavKey>,
    override val previousEntries: List<NavEntry<NavKey>>,
) : Scene<NavKey> {
    override val key: Any = entry.contentKey
    override val entries: List<NavEntry<NavKey>> = listOf(entry)
    override val content: @Composable () -> Unit = { entry.Content() }

    override fun equals(other: Any?) =
        other is RootTabScene && entry == other.entry && previousEntries == other.previousEntries

    override fun hashCode() = entry.hashCode() * 31 + previousEntries.hashCode()
}
