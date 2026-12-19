package app.velor.feature.root.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.router.interfaces.NavGraph
import app.velor.feature.root.presentation.ui.root.component.PlaceholderScreen
import kotlinx.serialization.modules.PolymorphicModuleBuilder

internal class PlaceholderNavGraph : NavGraph {
    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<RootPlaceholderNavKey> { key -> PlaceholderScreen(slot = key.slot) }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(RootPlaceholderNavKey::class, RootPlaceholderNavKey.serializer())
    }
}
