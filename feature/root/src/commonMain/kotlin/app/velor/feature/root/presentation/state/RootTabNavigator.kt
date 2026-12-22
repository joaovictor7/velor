package app.velor.feature.root.presentation.state

import androidx.navigation3.runtime.NavKey

internal class RootTabNavigator {

    fun select(stack: MutableList<NavKey>, key: NavKey) {
        if (stack.lastOrNull() == key) return
        stack.remove(key)
        stack.add(key)
    }
}
