package app.velor.core.router.interfaces

import androidx.navigation3.runtime.NavKey
import app.velor.core.router.model.RootTab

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
     * Screen opened by the primary action of the root navigation. It must be registered by a [NavGraph] of the main
     * display; the action is hidden while no graph declares it.
     * It is read again at every tap, so a graph can hand out a new key each time.
     */
    val launchNavKey: NavKey? get() = null
}
