package app.velor.feature.categories.navigation

import app.velor.core.router.interfaces.SettingsEntryProvider
import app.velor.core.router.model.SettingsEntry
import app.velor.core.router.navkey.categories.CategoriesNavKey
import app.velor.feature.categories.resources.Res
import app.velor.feature.categories.resources.categories_title

internal class CategoriesSettingsEntries(enabled: Boolean) : SettingsEntryProvider {
    override val entries = if (enabled) {
        listOf(SettingsEntry(title = Res.string.categories_title, navKey = CategoriesNavKey, order = ORDER))
    } else {
        emptyList()
    }

    private companion object {
        const val ORDER = 10
    }
}
