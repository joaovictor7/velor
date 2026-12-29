package app.velor.core.designsystem.extension

import androidx.compose.ui.dom.domEventOrNull
import androidx.compose.ui.input.key.KeyEvent

internal actual val sideArrowsChangeItem: Boolean = true

internal actual val KeyEvent.isRepeat: Boolean get() = domEventOrNull?.repeat == true
