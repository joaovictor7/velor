package app.velor.core.router.navstack

/**
 * Whether the system back first steps through what is open inside a screen (a tab, a search) before leaving it. It is
 * false where back is an edge swipe that only makes sense for screens pushed on top of others.
 */
expect val systemBackStepsWithinScreens: Boolean
