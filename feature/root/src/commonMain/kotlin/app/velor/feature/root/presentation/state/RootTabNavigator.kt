package app.velor.feature.root.presentation.state

import androidx.navigation3.runtime.NavKey

internal class RootTabNavigator {

    fun select(stack: MutableList<NavKey>, key: NavKey) {
        if (stack.lastOrNull() == key) return
        stack.remove(key)
        stack.add(key)
    }

    fun returnsToStartOnBack(stack: List<NavKey>, start: NavKey, covered: Boolean, stepsWithinScreens: Boolean) =
        stepsWithinScreens && !covered && stack.lastOrNull() != start
}
