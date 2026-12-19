package app.velor.presentation.extension

import android.graphics.Color
import androidx.activity.SystemBarStyle
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.model.AppThemeModel

val AppThemeModel.systemBarStyles
    get() = statusBarsTheme.barStyle() to theme.barStyle()

private fun Theme.barStyle() = when (this) {
    Theme.AUTO -> SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
    Theme.DARK -> SystemBarStyle.dark(Color.TRANSPARENT)
    Theme.LIGHT -> SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
}
