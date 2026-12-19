package app.velor.core.router.interfaces

import app.velor.core.router.model.SettingsEntry

/**
 * Rows a feature adds to Settings, each opening [SettingsEntry.navKey] in the main display. Bind it with its own
 * qualifier; Settings collects every binding and never knows the features.
 */
interface SettingsEntryProvider {
    val entries: List<SettingsEntry>
}
