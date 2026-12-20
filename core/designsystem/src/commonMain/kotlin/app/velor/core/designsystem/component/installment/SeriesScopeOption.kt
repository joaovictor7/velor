package app.velor.core.designsystem.component.installment

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme

/**
 * Card that acts on tap (no selected state) to choose how far an edit reaches in a series of installments: [title] and
 * [supportingText] share a line (the supporting text drops below when they do not fit) and the bar shows which
 * installments of [total] are in [highlighted]. The screen reader reads the title and the supporting text.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeriesScopeOption(
    modifier: Modifier = Modifier,
    title: String,
    supportingText: String,
    highlighted: Set<Int>,
    total: Int,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface, shape)
            .border(VelorTheme.stroke.hairline, colors.line, shape)
            .pointerInteraction(shape = shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(VelorTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
        ) {
            Text(
                modifier = Modifier.padding(end = VelorTheme.spacing.xs),
                text = title,
                variant = TextVariant.Subtitle,
                color = colors.ink,
            )
            Text(text = supportingText, variant = TextVariant.Caption, color = colors.muted)
        }
        InstallmentRangeMarks(highlighted = highlighted, total = total)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            SeriesScopeOption(
                title = "Só esta",
                supportingText = "As outras não mudam",
                highlighted = setOf(7),
                total = 12,
                onClick = {},
            )
            SeriesScopeOption(
                title = "Esta e as próximas",
                supportingText = "6 parcelas",
                highlighted = (7..12).toSet(),
                total = 12,
                onClick = {},
            )
        }
    }
}

@Composable
@Preview(name = "320dp 1.3x", widthDp = 320)
private fun NarrowLargeFontPreview() {
    VelorTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
            Column(
                modifier = Modifier.padding(VelorTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
            ) {
                SeriesScopeOption(
                    title = "Esta e as próximas",
                    supportingText = "36 parcelas",
                    highlighted = (13..48).toSet(),
                    total = 48,
                    onClick = {},
                )
            }
        }
    }
}
