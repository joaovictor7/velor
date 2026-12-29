package app.velor.core.designsystem.component.choice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.velor.core.designsystem.theme.VelorTheme

@Composable
internal fun RadioMark(selected: Boolean, outline: Color = VelorTheme.colors.line) {
    val colors = VelorTheme.colors
    Box(
        modifier = Modifier
            .size(VelorTheme.sizing.iconLg)
            .border(VelorTheme.stroke.regular, if (selected) colors.primary else outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(VelorTheme.spacing.sm)
                    .background(colors.primary, CircleShape),
            )
        }
    }
}
