package app.velor.core.designsystem.composition

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import app.velor.core.designsystem.extension.TextEditingTracker
import app.velor.core.designsystem.window.WindowWidthClass

val LocalWindowWidthClass = compositionLocalOf { WindowWidthClass.Compact }
internal val LocalTextEditingTracker = staticCompositionLocalOf { TextEditingTracker() }
