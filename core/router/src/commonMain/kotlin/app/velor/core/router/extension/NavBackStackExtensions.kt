package app.velor.core.router.extension

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import app.velor.core.router.enums.NavigationMode
import app.velor.core.router.model.NavigationModel

val NavBackStack<NavKey>.currentNavKey: NavKey? get() = lastOrNull()

fun NavBackStack<NavKey>.navigateTo(navigationModel: NavigationModel) {
    if (lastOrNull() == navigationModel.navKey) return
    when (navigationModel.navigationMode) {
        NavigationMode.REMOVE_CURRENT_SCREEN -> {
            removeLastOrNull()
            if (lastOrNull() != navigationModel.navKey) add(navigationModel.navKey)
        }
        NavigationMode.REMOVE_ALL_SCREENS_STACK -> {
            clear()
            add(navigationModel.navKey)
        }
        null -> add(navigationModel.navKey)
    }
}

fun NavBackStack<NavKey>.showAboveRoot(navKey: NavKey?) {
    while (size > 1) removeLastOrNull()
    navKey?.let(::add)
}

fun NavBackStack<NavKey>.showOnTop(navKey: NavKey) {
    if (lastOrNull() == navKey) return
    removeAboveRoot(navKey)
    add(navKey)
}

fun NavBackStack<NavKey>.navigateBack() {
    if (size > 1) removeLastOrNull()
}

fun NavBackStack<NavKey>.removeAboveRoot(navKey: NavKey) {
    for (index in lastIndex downTo 1) {
        if (this[index] == navKey) {
            removeAt(index)
            if (index < size && this[index] == this[index - 1]) removeAt(index)
        }
    }
}

/** Keeps a restored stack that starts at [root]; any other one is replaced by [root] alone. */
fun NavBackStack<NavKey>.resumeAt(root: NavKey) {
    if (firstOrNull() != root) navigateTo(NavigationModel(root, NavigationMode.REMOVE_ALL_SCREENS_STACK))
}
