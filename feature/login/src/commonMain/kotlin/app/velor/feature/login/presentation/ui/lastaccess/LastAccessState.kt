package app.velor.feature.login.presentation.ui.lastaccess

import app.velor.core.domain.model.lastaccess.LastAccessSnapshot

internal sealed interface LastAccessState {
    data object Loading : LastAccessState
    data object Sample : LastAccessState
    data class Recorded(val snapshot: LastAccessSnapshot) : LastAccessState
}
