package app.velor.core.designsystem.component.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.chart.enums.DeltaTrend
import app.velor.core.designsystem.component.delta.DeltaLabel
import app.velor.core.designsystem.component.icontile.IconTile
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.ic_tag
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import org.jetbrains.compose.resources.painterResource

private val rowVerticalPadding = VelorTheme.spacing.xs
private val sectionGap = VelorTheme.spacing.xs
private val barGap = VelorTheme.spacing.sm
private val valueMinWidth = VelorTheme.sizing.amountMinWidth
private val deltaWidth = VelorTheme.sizing.deltaWidth
private val trackHeight = VelorTheme.spacing.xs
private val trackRadius = VelorTheme.radius.tiny
private val chevronSize = VelorTheme.sizing.iconSm

/**
 * Ranking line with the share bar and [percentLabel] beside the name. With [icon] the row gets a leading slot and no
 * chevron; [previousFraction] draws a tick on the bar at the previous period's value, on the same scale as [fraction].
 * When either is set, [delta] is drawn with a triangle, so it must not carry its own arrow glyph; otherwise it keeps
 * the plain coloured text. While values are hidden the track is empty, without the previous tick, and [percentLabel]
 * keeps its space but is neither drawn nor read; [delta] and [deltaDescription] are the caller's to keep free of
 * values. [animateEntry] makes the bar grow from the start when it appears; to replay it for another period, wrap the
 * ranking in `key`. A non-null [selected] makes the row one of a choice, filled when it is the chosen one.
 */
@Composable
fun RankingBar(
    modifier: Modifier = Modifier,
    name: String,
    valueCents: Long,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    percentLabel: String,
    fraction: Float,
    delta: String? = null,
    deltaTrend: DeltaTrend = DeltaTrend.Flat,
    deltaDescription: String? = null,
    icon: (@Composable () -> Unit)? = null,
    previousFraction: Float? = null,
    animateEntry: Boolean = false,
    selected: Boolean? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    val hidden = LocalPrivacy.current
    val scale = rememberEntryScale(animate = animateEntry && !hidden)
    val trackShape = RoundedCornerShape(trackRadius)
    val deltaColor = when (deltaTrend) {
        DeltaTrend.Up -> colors.expense
        DeltaTrend.Down -> colors.income
        DeltaTrend.Flat -> colors.muted
    }
    val comparison = icon != null || previousFraction != null
    val trackColor = if (selected == true) colors.surface else colors.surface2
    val selection = if (selected == null) {
        Modifier
    } else {
        Modifier
            .clip(RoundedCornerShape(VelorTheme.radius.medium))
            .background(if (selected) colors.surface2 else Color.Transparent)
    }
    val click = when {
        onClick == null -> Modifier
        selected == null -> Modifier.clickable(role = Role.Button, onClick = onClick)
        else -> Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(selection)
            .then(click)
            .padding(
                horizontal = if (selected == null) 0.dp else VelorTheme.spacing.xs,
                vertical = rowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        icon?.invoke()
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(sectionGap)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
            ) {
                Row(
                    modifier = Modifier.weight(1f).alignByBaseline(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                ) {
                    Text(
                        modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
                        text = name,
                        variant = TextVariant.BodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        modifier = Modifier.alignByBaseline().then(
                            if (hidden) Modifier.alpha(0f).clearAndSetSemantics { } else Modifier,
                        ),
                        text = percentLabel,
                        variant = TextVariant.MonoCaption,
                        color = colors.muted,
                    )
                }
                MoneyText(
                    modifier = Modifier.widthIn(min = valueMinWidth).alignByBaseline(),
                    cents = valueCents,
                    currencyCode = currencyCode,
                    variant = TextVariant.AmountSmall,
                    textAlign = TextAlign.End,
                )
                if (onClick != null && icon == null) {
                    Icon(
                        modifier = Modifier.size(chevronSize),
                        painter = painterResource(Res.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = colors.muted,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(barGap),
            ) {
                Box(modifier = Modifier.weight(1f).height(trackHeight)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(trackHeight)
                            .background(trackColor, trackShape)
                    ) {
                        if (!hidden) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                                    .height(trackHeight)
                                    .growRight(scale)
                                    .background(colors.primary, trackShape)
                            )
                        }
                    }
                    if (previousFraction != null && !hidden) {
                        Box(
                            modifier = Modifier.fillMaxWidth(previousFraction.coerceIn(0f, 1f)),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Box(
                                modifier = Modifier
                                    .requiredHeight(trackHeight * 2)
                                    .width(VelorTheme.stroke.regular)
                                    .background(colors.ink, trackShape)
                            )
                        }
                    }
                }
                if (delta != null && comparison) {
                    Box(modifier = Modifier.width(deltaWidth), contentAlignment = Alignment.CenterEnd) {
                        DeltaLabel(text = delta, trend = deltaTrend, description = deltaDescription)
                    }
                } else if (delta != null) {
                    MaterialText(
                        modifier = Modifier.width(deltaWidth).then(
                            if (deltaDescription == null) {
                                Modifier
                            } else {
                                Modifier.clearAndSetSemantics { contentDescription = deltaDescription }
                            },
                        ),
                        text = delta,
                        style = VelorTheme.typography.monoSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = deltaColor,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            RankingBar(
                name = "Pagamentos",
                valueCents = 421090,
                percentLabel = "25%",
                fraction = 1f,
                delta = "▲ 12% vs nov",
                deltaTrend = DeltaTrend.Up,
                onClick = { },
            )
            RankingBar(
                name = "Moradia",
                valueCents = 389000,
                percentLabel = "23%",
                fraction = 0.7f,
                delta = "▼ 4% vs nov",
                deltaTrend = DeltaTrend.Down,
                onClick = { },
            )
            RankingBar(name = "Carro", valueCents = 210000, percentLabel = "21%", fraction = 0.46f, delta = "novo")
            RankingBar(
                name = "Mercado",
                valueCents = 182000,
                percentLabel = "11%",
                fraction = 0.44f,
                previousFraction = 0.36f,
                delta = "12%",
                deltaTrend = DeltaTrend.Up,
                icon = { IconTile(icon = Res.drawable.ic_tag) },
                onClick = { },
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun HiddenPreview() {
    VelorTheme {
        CompositionLocalProvider(LocalPrivacy provides true) {
            Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                RankingBar(
                    name = "Mercado",
                    valueCents = 182000,
                    percentLabel = "11%",
                    fraction = 0.44f,
                    previousFraction = 0.36f,
                    delta = "12%",
                    deltaTrend = DeltaTrend.Up,
                    icon = { IconTile(icon = Res.drawable.ic_tag) },
                    onClick = { },
                )
                RankingBar(name = "Carro", valueCents = 210000, percentLabel = "21%", fraction = 0.46f)
            }
        }
    }
}

@Composable
@Preview(name = "320dp 1.3x", widthDp = 320)
private fun NarrowLargeFontPreview() {
    VelorTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
            Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                RankingBar(
                    name = "Alimentação fora de casa e delivery",
                    valueCents = 182000,
                    percentLabel = "11%",
                    fraction = 0.44f,
                    previousFraction = 0.36f,
                    delta = "12% vs nov",
                    deltaTrend = DeltaTrend.Up,
                    icon = { IconTile(icon = Res.drawable.ic_tag) },
                    onClick = { },
                )
            }
        }
    }
}
