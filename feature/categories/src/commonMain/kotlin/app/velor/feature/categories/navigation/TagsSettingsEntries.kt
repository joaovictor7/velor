package app.velor.feature.categories.navigation

import app.velor.core.designsystem.resources.ic_hash
import app.velor.core.router.interfaces.SettingsEntryProvider
import app.velor.core.router.model.SettingsEntry
import app.velor.core.router.navkey.tags.TagsNavKey
import app.velor.feature.categories.resources.Res
import app.velor.feature.categories.resources.tags_title
import app.velor.core.designsystem.resources.Res as DesignSystemRes

internal class TagsSettingsEntries : SettingsEntryProvider {
    override val entries = listOf(
        SettingsEntry(
            title = Res.string.tags_title,
            navKey = TagsNavKey,
            order = ORDER,
            icon = DesignSystemRes.drawable.ic_hash,
        ),
    )

    private companion object {
        const val ORDER = 11
    }
}
