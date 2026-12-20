package app.velor.core.domain.repository

import app.velor.core.domain.enums.Theme
import kotlinx.coroutines.flow.Flow

/** Preferences of the app that survive restarts and are shared by every feature. */
interface AppPreferencesRepository {
    val theme: Flow<Theme>

    /** Whether money values are replaced by a mask on every screen. */
    val hideValues: Flow<Boolean>

    suspend fun setTheme(theme: Theme)

    suspend fun setHideValues(hidden: Boolean)
}
