package app.velor.feature.settings.analytic.screen

import app.velor.feature.settings.analytic.SettingsModuleAnalytic

internal object ExportDataScreenAnalytic : SettingsModuleAnalytic() {
    private const val SCREEN = "export_data"
    override val screen = SCREEN
}

internal object ImportDataScreenAnalytic : SettingsModuleAnalytic() {
    private const val SCREEN = "import_data"
    override val screen = SCREEN
}

internal object SyncScreenAnalytic : SettingsModuleAnalytic() {
    private const val SCREEN = "sync"
    override val screen = SCREEN
}
