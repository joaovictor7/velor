package app.velor.core.designsystem.component.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import app.velor.core.designsystem.component.progress.ProgressLine
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.theme.VelorTheme

@Composable
internal fun AccountWeightBar(modifier: Modifier = Modifier, weight: AccountWeight) {
    if (LocalPrivacy.current) return
    val colors = VelorTheme.colors
    Row(
        modifier = modifier.then(
            if (weight.description == null) Modifier else Modifier.clearAndSetSemantics {
                contentDescription = weight.description
            },
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Box(modifier = Modifier.weight(1f).clearAndSetSemantics { }) {
            ProgressLine(fraction = weight.fraction, color = colors.primary, trackColor = colors.surface2)
        }
        Text(text = weight.label, variant = TextVariant.MonoCaption, maxLines = 1)
    }
}
