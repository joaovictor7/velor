package app.velor.feature.settings.presentation.message

import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.toast_action_failed
import app.velor.core.designsystem.component.toast.ToastMessage
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.feature.settings.resources.Res
import app.velor.feature.settings.resources.settings_principal_currency_failed
import org.jetbrains.compose.resources.StringResource

internal enum class SettingsMessage(override val text: StringResource, override val kind: ToastKind) : ToastMessage {
    PrincipalCurrencyFailed(Res.string.settings_principal_currency_failed, ToastKind.Error),
    NotificationsFailed(DesignSystemRes.string.toast_action_failed, ToastKind.Error),
}
