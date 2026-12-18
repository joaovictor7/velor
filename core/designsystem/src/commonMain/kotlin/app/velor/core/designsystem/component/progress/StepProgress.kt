package app.velor.core.designsystem.component.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.step_progress
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

private val segmentHeight = VelorTheme.spacing.xxs
private val segmentGap = VelorTheme.spacing.xxs

@Composable
fun StepProgress(
    modifier: Modifier = Modifier,
    steps: Int,
    current: Int,
    showLabel: Boolean = true,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.full)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(segmentGap),
        ) {
            for (step in 1..steps) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(segmentHeight)
                        .background(if (step <= current) colors.primary else colors.line, shape)
                )
            }
        }
        if (showLabel) {
            Text(text = stringResource(Res.string.step_progress, current, steps), variant = TextVariant.Kicker)
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            StepProgress(steps = 3, current = 1)
            StepProgress(steps = 3, current = 3)
        }
    }
}
