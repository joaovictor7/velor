package app.velor.core.data.repository

import app.velor.core.data.datasource.StatusBarsThemeDataSource
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.repository.SystemBarsThemeRepository

internal class SystemBarsThemeRepositoryImpl(
    private val statusBarsThemeDataSource: StatusBarsThemeDataSource,
) : SystemBarsThemeRepository {

    override fun getStatusBarsTheme() = statusBarsThemeDataSource.statusBarsTheme

    override fun setStatusBarsTheme(theme: Theme?) {
        statusBarsThemeDataSource.setStatusBarsTheme(theme)
    }
}