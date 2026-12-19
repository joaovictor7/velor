package app.velor.shared.domain.usecase

import app.velor.core.domain.enums.Theme
import app.velor.core.domain.model.AppThemeModel
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.domain.repository.SystemBarsThemeRepository
import kotlinx.coroutines.flow.combine

internal class GetAppThemeUseCase(
    private val appPreferencesRepository: AppPreferencesRepository,
    private val statusBarsThemeRepository: SystemBarsThemeRepository,
) {
    operator fun invoke() = combine(
        appPreferencesRepository.theme,
        statusBarsThemeRepository.getStatusBarsTheme(),
    ) { theme: Theme, systemBarsTheme: Theme? ->
        AppThemeModel(theme = theme, statusBarsTheme = systemBarsTheme ?: theme)
    }
}
