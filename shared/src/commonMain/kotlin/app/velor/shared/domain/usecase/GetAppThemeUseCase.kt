package app.velor.shared.domain.usecase

import app.velor.core.domain.enums.Theme
import app.velor.core.domain.model.AppThemeModel
import app.velor.core.domain.repository.SystemBarsThemeRepository
import kotlinx.coroutines.flow.map

internal class GetAppThemeUseCase(
    private val statusBarsThemeRepository: SystemBarsThemeRepository,
) {
    operator fun invoke() = statusBarsThemeRepository.getStatusBarsTheme().map { systemBarsTheme ->
        AppThemeModel(statusBarsTheme = systemBarsTheme ?: Theme.AUTO)
    }
}
