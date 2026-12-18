package app.velor.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import app.velor.core.designsystem.composition.LocalAppTheme
import app.velor.core.designsystem.extension.isDarkMode
import app.velor.core.domain.enums.Theme

@Composable
fun VelorTheme(
    theme: Theme = Theme.AUTO,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = getColorScheme(dynamicColor, theme)
    CompositionLocalProvider(LocalAppTheme provides theme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = {
                Surface(content = content)
            }
        )
    }
}

@Composable
private fun getColorScheme(dynamicColor: Boolean, theme: Theme): ColorScheme {
    val darkTheme = theme.isDarkMode
    return platformColorScheme(dynamicColor, darkTheme)
        ?: if (darkTheme) darkColorScheme else lightColorScheme
}
