package app.velor.core.designsystem.component.sheet

import androidx.compose.runtime.compositionLocalOf

/** Lets whoever removes a sheet from composition animate it out first. */
class SheetExit {
    internal var closing = false
        private set
    internal var animation: suspend () -> Unit = {}

    suspend fun hide() {
        closing = true
        animation()
    }
}

val LocalSheetExit = compositionLocalOf<SheetExit?> { null }
