package app.velor.core.router.navstack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.savedstate.serialization.SavedStateConfiguration
import app.velor.core.router.interfaces.NavGraph
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

@Composable
fun rememberNavGraphBackStack(
    navGraphs: List<NavGraph>,
    vararg elements: NavKey,
): NavBackStack<NavKey> {
    val configuration = remember(navGraphs) { savedStateConfiguration(navGraphs) }
    return rememberNavBackStack(configuration, *elements)
}

internal fun savedStateConfiguration(navGraphs: List<NavGraph>) = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            navGraphs.forEach { navGraph ->
                navGraph.run { registerNavKeys() }
            }
        }
    }
}
