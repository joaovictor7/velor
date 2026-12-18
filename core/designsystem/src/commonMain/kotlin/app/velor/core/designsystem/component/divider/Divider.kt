package app.velor.core.designsystem.component.divider

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.theme.VelorTheme

@Composable
fun Divider(
    modifier: Modifier = Modifier,
    color: Color = VelorTheme.colors.line,
) {
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(VelorTheme.stroke.hairline)
            .background(color)
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.semiLarge)) {
            Divider()
        }
    }
}
