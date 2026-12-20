package app.velor.feature.profile.navigation

import app.velor.core.router.interfaces.SettingsEntryProvider
import app.velor.core.router.model.SettingsEntry
import app.velor.core.router.navkey.profile.ProfileNavKey
import app.velor.feature.profile.resources.Res
import app.velor.feature.profile.resources.ic_profile
import app.velor.feature.profile.resources.profile_title

internal class ProfileSettingsEntries : SettingsEntryProvider {
    override val entries = listOf(
        SettingsEntry(
            title = Res.string.profile_title,
            navKey = ProfileNavKey,
            order = ORDER,
            icon = Res.drawable.ic_profile,
        ),
    )

    private companion object {
        const val ORDER = 0
    }
}
