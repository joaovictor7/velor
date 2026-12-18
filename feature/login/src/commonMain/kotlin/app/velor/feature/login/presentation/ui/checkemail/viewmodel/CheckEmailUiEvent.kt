package app.velor.feature.login.presentation.ui.checkemail.viewmodel

import app.velor.core.designsystem.component.toast.enums.ToastKind
import org.jetbrains.compose.resources.StringResource

internal sealed interface CheckEmailUiEvent {
    data class ShowToast(
        val message: StringResource,
        val formatArgs: List<String> = emptyList(),
        val kind: ToastKind = ToastKind.Info,
    ) : CheckEmailUiEvent
}
