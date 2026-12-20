package app.velor.feature.root.presentation.state

import androidx.navigation3.runtime.NavKey

internal class RootTabNavigator {

    fun select(stack: MutableList<NavKey>, key: NavKey) {
        if (stack.lastOrNull() == key) return
        stack.remove(key)
        stack.add(key)
    }

    /** Back from any tab selects [home]; there is nothing to go back to once [home] is on top. */
    fun back(stack: MutableList<NavKey>, home: NavKey) = select(stack, home)

    /** What lies behind the top of [entries]: the home entry, unless the top is the home entry itself. */
    fun <T> previousOf(entries: List<T>, isHome: (T) -> Boolean): List<T> {
        val top = entries.lastOrNull() ?: return emptyList()
        if (isHome(top)) return emptyList()
        return entries.firstOrNull(isHome)?.let { listOf(it) } ?: emptyList()
    }
}
