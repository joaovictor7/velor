package app.velor.core.designsystem.extension

import androidx.compose.ui.graphics.Color

fun Color.opacity(
    value: Float
) = this.copy(alpha = value)