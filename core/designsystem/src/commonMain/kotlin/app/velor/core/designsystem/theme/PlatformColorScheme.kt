package app.velor.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable

@Composable
internal expect fun platformColorScheme(dynamicColor: Boolean, darkTheme: Boolean): ColorScheme?
