package app.velor.core.data.datasource

import app.velor.core.domain.enums.Theme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal class StatusBarsThemeDataSource {

    private val _statusBarsTheme = MutableStateFlow<Theme?>(null)
    val statusBarsTheme = _statusBarsTheme.asStateFlow()

    fun setStatusBarsTheme(theme: Theme?) {
        _statusBarsTheme.update { theme }
    }
}