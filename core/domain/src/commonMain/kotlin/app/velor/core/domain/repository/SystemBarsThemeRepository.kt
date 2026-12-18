package app.velor.core.domain.repository

import app.velor.core.domain.enums.Theme
import kotlinx.coroutines.flow.Flow

interface SystemBarsThemeRepository {
    fun getStatusBarsTheme(): Flow<Theme?>
    fun setStatusBarsTheme(theme: Theme?)
}