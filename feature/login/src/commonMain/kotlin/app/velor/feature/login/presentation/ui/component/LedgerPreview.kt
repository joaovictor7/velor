package app.velor.feature.login.presentation.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_sample_date_1
import app.velor.feature.login.resources.login_sample_date_2
import app.velor.feature.login.resources.login_sample_date_3
import app.velor.feature.login.resources.login_sample_date_4
import app.velor.feature.login.resources.login_sample_name_1
import app.velor.feature.login.resources.login_sample_name_2
import app.velor.feature.login.resources.login_sample_name_3
import app.velor.feature.login.resources.login_sample_name_4
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val DIVIDER_ALPHA = 0.12f
private const val SIGLA_ALPHA = 0.1f
private const val PAST_TICK_ALPHA = 0.55f
private const val FUTURE_TICK_ALPHA = 0.18f
private const val TODAY_TICK_INDEX = 17
private const val TICK_COUNT = 31
private val valueBlur = VelorTheme.spacing.xs
private val valueBlurInset = VelorTheme.spacing.md
private val tickHeights = with(VelorTheme.spacing) { listOf(xs, md, xs, sm, md, xs) }
private val todayTickHeight = VelorTheme.spacing.lg

private data class SampleRow(
    val date: StringResource,
    val sigla: String,
    val name: StringResource,
    val value: String,
)

private val sampleRows = listOf(
    SampleRow(Res.string.login_sample_date_1, "SU", Res.string.login_sample_name_1, "- 160,30"),
    SampleRow(Res.string.login_sample_date_2, "AS", Res.string.login_sample_name_2, "- 55,90"),
    SampleRow(Res.string.login_sample_date_3, "PR", Res.string.login_sample_name_3, "- 380,44"),
    SampleRow(Res.string.login_sample_date_4, "AL", Res.string.login_sample_name_4, "- 29,30"),
)

@Composable
internal fun LedgerPreview(wide: Boolean, modifier: Modifier = Modifier) {
    val colors = VelorTheme.colors
    val maxWidth = if (wide) VelorTheme.sizing.maxWidthWide else Dp.Unspecified
    Column(modifier = modifier.fillMaxWidth().widthIn(max = maxWidth)) {
        sampleRows.forEach { row ->
            Divider(color = colors.onHero.copy(alpha = DIVIDER_ALPHA))
            Row(
                modifier = Modifier.padding(vertical = if (wide) VelorTheme.spacing.sm else VelorTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(
                    if (wide) VelorTheme.spacing.md else VelorTheme.spacing.sm
                ),
            ) {
                Text(
                    modifier = Modifier.widthIn(
                        min = if (wide) VelorTheme.sizing.controlLg else VelorTheme.sizing.controlMd
                    ),
                    text = stringResource(row.date),
                    variant = TextVariant.MonoSmall,
                    color = colors.heroMuted,
                )
                Box(
                    modifier = Modifier
                        .size(VelorTheme.sizing.controlXs)
                        .background(
                            color = colors.onHero.copy(alpha = SIGLA_ALPHA),
                            shape = RoundedCornerShape(VelorTheme.radius.small),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = row.sigla, variant = TextVariant.MonoSmall, color = colors.onHero)
                }
                Text(
                    modifier = Modifier.weight(1f),
                    text = stringResource(row.name),
                    variant = TextVariant.BodyMedium,
                    color = colors.onHero,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    modifier = Modifier
                        .padding(end = valueBlurInset)
                        .blur(valueBlur, BlurredEdgeTreatment.Unbounded),
                    text = row.value,
                    variant = TextVariant.AmountSmall,
                    color = colors.onHero,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = VelorTheme.spacing.md),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
        ) {
            repeat(TICK_COUNT) { index ->
                val isToday = index == TODAY_TICK_INDEX
                val color: Color = when {
                    isToday -> colors.heroIncome
                    index < TODAY_TICK_INDEX -> colors.onHero.copy(alpha = PAST_TICK_ALPHA)
                    else -> colors.onHero.copy(alpha = FUTURE_TICK_ALPHA)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (isToday) todayTickHeight else tickHeights[index % tickHeights.size])
                        .background(color, RoundedCornerShape(VelorTheme.radius.tiny)),
                )
            }
        }
    }
}
