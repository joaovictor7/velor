package app.velor.feature.login.presentation.ui.signin.viewmodel

import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.core.router.model.NavigationModel
import org.jetbrains.compose.resources.StringResource

internal sealed interface SignInUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : SignInUiEvent

    data class ShowToast(
        val message: StringResource,
        val formatArgs: List<String> = emptyList(),
        val kind: ToastKind = ToastKind.Info,
    ) : SignInUiEvent
}
