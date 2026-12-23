package app.velor.core.router.interfaces

import androidx.navigation3.runtime.NavKey
import app.velor.core.router.model.RootTab
import app.velor.core.router.navkey.transactions.TransactionEntryKind

/**
 * Navigation graph of a feature shown inside the root dock.
 * Bind it only as [RootFeatureNavGraph], never also as [NavGraph], or its entries are registered in both displays.
 */
interface RootFeatureNavGraph : NavGraph {
    /**
     * Tabs whose root screens this graph registers. A slot that no graph claims shows a placeholder; claiming it
     * replaces the placeholder without any change to the root.
     */
    val tabs: List<RootTab> get() = emptyList()

    /**
     * Screens opened by the primary action of the root navigation, one per type of entry. They must be registered by a
     * [NavGraph] of the main display; the action is hidden while no graph declares them.
     * They are read again at every tap, so a graph can hand out new keys each time.
     */
    val launchNavKeys: Map<TransactionEntryKind, NavKey> get() = emptyMap()
}
