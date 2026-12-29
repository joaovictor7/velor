package app.velor.core.designsystem.extension

import androidx.compose.ui.input.key.KeyEvent

internal actual val sideArrowsChangeItem: Boolean = false

internal actual val KeyEvent.isRepeat: Boolean get() = nativeKeyEvent.repeatCount > 0
