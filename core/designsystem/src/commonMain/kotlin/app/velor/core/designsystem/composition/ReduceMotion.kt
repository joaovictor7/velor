package app.velor.core.designsystem.composition

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** True when the user asked the system to reduce motion; decorative animations should then be skipped. */
val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
internal expect fun rememberSystemReduceMotion(): Boolean
