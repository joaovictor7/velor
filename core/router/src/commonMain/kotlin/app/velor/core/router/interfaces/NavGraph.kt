package app.velor.core.router.interfaces

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.modules.PolymorphicModuleBuilder

/**
 * Navigation graph contributed by a module.
 *
 * Every [NavKey] used by its entries must be registered in [registerNavKeys]; a missing key only fails when
 * the state is saved (configuration change or process death), never on the first navigation.
 */
interface NavGraph {
    fun EntryProviderScope<NavKey>.registerEntries()

    fun PolymorphicModuleBuilder<NavKey>.registerNavKeys()
}
