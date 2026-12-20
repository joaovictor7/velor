package app.velor.core.designsystem.composition

import androidx.compose.runtime.staticCompositionLocalOf
import app.velor.core.designsystem.component.toast.ToastState

val LocalToastState = staticCompositionLocalOf<ToastState?> { null }
