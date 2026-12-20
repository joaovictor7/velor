package app.velor.feature.settings.navigation

import app.velor.core.router.interfaces.SettingsEntryProvider
import app.velor.core.router.model.SettingsEntry
import app.velor.core.router.navkey.settings.ExportDataNavKey
import app.velor.core.router.navkey.settings.ImportDataNavKey
import app.velor.feature.settings.resources.Res
import app.velor.feature.settings.resources.settings_export_title
import app.velor.feature.settings.resources.settings_import_title
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.ic_export
import app.velor.core.designsystem.resources.ic_import

internal const val DATA_EXCHANGE_FIRST_ORDER = 20

internal class DataExchangeSettingsEntries(enabled: Boolean) : SettingsEntryProvider {
    override val entries = if (enabled) {
        listOf(
            SettingsEntry(
                title = Res.string.settings_export_title,
                navKey = ExportDataNavKey,
                order = EXPORT_ORDER,
                icon = DesignSystemRes.drawable.ic_export,
            ),
            SettingsEntry(
                title = Res.string.settings_import_title,
                navKey = ImportDataNavKey,
                order = IMPORT_ORDER,
                icon = DesignSystemRes.drawable.ic_import,
            ),
        )
    } else {
        emptyList()
    }

    private companion object {
        const val EXPORT_ORDER = DATA_EXCHANGE_FIRST_ORDER
        const val IMPORT_ORDER = 21
    }
}
