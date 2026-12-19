package app.velor.feature.login.presentation.ui.signuppassword.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface SignUpPasswordUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : SignUpPasswordUiEvent
}
