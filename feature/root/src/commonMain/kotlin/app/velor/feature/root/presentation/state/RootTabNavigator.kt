package app.velor.feature.root.presentation.state

import androidx.navigation3.runtime.NavKey

internal class RootTabNavigator(private val startKey: NavKey) {

    fun select(stack: MutableList<NavKey>, key: NavKey) {
        if (stack.lastOrNull() == key) return
        if (key == startKey) {
            stack.clear()
        } else {
            stack.remove(key)
        }
        stack.add(key)
    }
}
