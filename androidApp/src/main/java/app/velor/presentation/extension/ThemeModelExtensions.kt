package app.velor.presentation.extension

import android.graphics.Color
import androidx.activity.SystemBarStyle
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.model.AppThemeModel

val AppThemeModel.systemBarStyles
    get() = when (statusBarsTheme) {
        Theme.AUTO -> SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) to
                SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)

        Theme.DARK -> SystemBarStyle.dark(Color.TRANSPARENT) to
                SystemBarStyle.dark(Color.TRANSPARENT)

        Theme.LIGHT -> SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) to
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
    }
