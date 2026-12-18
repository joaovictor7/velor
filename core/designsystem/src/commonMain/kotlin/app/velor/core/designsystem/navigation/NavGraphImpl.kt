package app.velor.core.designsystem.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.designsystem.component.dialog.SimpleDialog
import app.velor.core.router.extension.navigateBack
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.navkey.dialog.SimpleDialogNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import kotlinx.serialization.modules.PolymorphicModuleBuilder

internal class NavGraphImpl : NavGraph {
    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<SimpleDialogNavKey> { dest ->
            val navBackStack = LocalMainNavBackStack.current
            SimpleDialog(dest) {
                navBackStack.navigateBack()
            }
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(SimpleDialogNavKey::class, SimpleDialogNavKey.serializer())
    }
}
