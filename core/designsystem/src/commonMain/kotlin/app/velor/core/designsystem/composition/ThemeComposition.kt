package app.velor.core.designsystem.composition

import androidx.compose.runtime.compositionLocalOf
import app.velor.core.domain.enums.Theme

val LocalAppTheme = compositionLocalOf { Theme.AUTO }
