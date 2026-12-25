package app.velor.feature.categories.navigation

import app.velor.core.router.interfaces.SettingsEntryProvider
import app.velor.core.router.model.SettingsEntry
import app.velor.core.router.navkey.categories.CategoriesNavKey
import app.velor.feature.categories.resources.Res
import app.velor.feature.categories.resources.categories_title
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.ic_tag

internal class CategoriesSettingsEntries : SettingsEntryProvider {
    override val entries = listOf(
        SettingsEntry(
            title = Res.string.categories_title,
            navKey = CategoriesNavKey,
            order = ORDER,
            icon = DesignSystemRes.drawable.ic_tag,
        ),
    )

    private companion object {
        const val ORDER = 10
    }
}
