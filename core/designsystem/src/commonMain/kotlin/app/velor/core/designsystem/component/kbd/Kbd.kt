package app.velor.core.designsystem.component.kbd

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.theme.VelorTheme

private val kbdRadius = VelorTheme.radius.small
private val kbdHorizontalPadding = VelorTheme.spacing.xs
private val kbdVerticalPadding = VelorTheme.spacing.xxs
private val kbdFontSize = 11.sp

@Composable
fun Kbd(
    modifier: Modifier = Modifier,
    text: String,
    borderColor: Color = VelorTheme.colors.line,
    contentColor: Color = VelorTheme.colors.muted,
) {
    MaterialText(
        modifier = modifier
            .border(VelorTheme.stroke.hairline, borderColor, RoundedCornerShape(kbdRadius))
            .padding(horizontal = kbdHorizontalPadding, vertical = kbdVerticalPadding),
        text = text,
        style = VelorTheme.typography.monoCaption.copy(fontSize = kbdFontSize, lineHeight = kbdFontSize),
        color = contentColor,
        maxLines = 1,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            Kbd(text = "N")
            Kbd(modifier = Modifier.padding(start = VelorTheme.spacing.xs), text = "1–4")
        }
    }
}
