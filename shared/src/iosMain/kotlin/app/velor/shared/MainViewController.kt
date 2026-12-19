package app.velor.shared

import androidx.compose.ui.window.ComposeUIViewController
import app.velor.core.domain.enums.Theme
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIViewController
import platform.UIKit.overrideUserInterfaceStyle

fun MainViewController(): UIViewController {
    lateinit var controller: UIViewController
    controller = ComposeUIViewController {
        App(onSystemBarsTheme = { theme -> controller.overrideUserInterfaceStyle = theme.toInterfaceStyle() })
    }
    return controller
}

private fun Theme.toInterfaceStyle(): UIUserInterfaceStyle = when (this) {
    Theme.LIGHT -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
    Theme.DARK -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
    Theme.AUTO -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
}
