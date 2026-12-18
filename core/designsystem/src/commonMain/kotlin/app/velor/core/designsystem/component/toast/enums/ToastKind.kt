package app.velor.core.designsystem.component.toast.enums

import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.resources.ic_error
import app.velor.core.designsystem.resources.ic_info
import org.jetbrains.compose.resources.DrawableResource

enum class ToastKind(internal val icon: DrawableResource) {
    Info(Res.drawable.ic_info),
    Success(Res.drawable.ic_check),
    Error(Res.drawable.ic_error)
}
