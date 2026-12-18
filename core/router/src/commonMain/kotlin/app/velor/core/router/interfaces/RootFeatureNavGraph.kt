package app.velor.core.router.interfaces

/**
 * Navigation graph of a feature shown inside the root dock.
 * Bind it only as [RootFeatureNavGraph], never also as [NavGraph], or its entries are registered in both displays.
 */
interface RootFeatureNavGraph : NavGraph
