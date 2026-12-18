package app.velor.feature.login.presentation.ui.signupname.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface SignUpNameUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : SignUpNameUiEvent
}
