package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.asyncimage.AsyncImage
import app.velor.core.designsystem.component.progress.InstallmentBadge
import app.velor.core.designsystem.component.progress.filledMarks
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_arrow_forward
import app.velor.core.designsystem.resources.ic_recurrence
import app.velor.core.designsystem.resources.installment_marks_description
import app.velor.core.designsystem.resources.ledger_entry_monthly
import app.velor.core.designsystem.resources.ledger_entry_yearly
import app.velor.core.designsystem.resources.ledger_transfer_description
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val LETTERS = 1
private const val SEPARATOR = "·"
private val markSize = VelorTheme.sizing.iconSm
private val markGap = VelorTheme.spacing.xxs
private val categoryMinWidth = VelorTheme.sizing.controlLg
private val accountMinWidth = VelorTheme.sizing.controlSm

internal class LedgerAccountMark(val name: String, val logoUrl: String?, val showName: Boolean = false)

private enum class Slot { Category, Separator, Account, Arrow, TransferTo, Repetition, RepetitionCompact, Announce }

private data class SlotId(val slot: Slot, val shrinkMin: Dp? = null)

private data class SlotData(val id: SlotId) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = id
}

private fun Modifier.slot(id: SlotId): Modifier = this then SlotData(id)

private fun LedgerAccountMark.slotId(slot: Slot): SlotId = when {
    logoUrl == null -> SlotId(slot, accountMinWidth)
    showName -> SlotId(slot, markSize + markGap + accountMinWidth)
    else -> SlotId(slot)
}

@Composable
internal fun LedgerSupportLine(
    modifier: Modifier = Modifier,
    category: String? = null,
    categoryDescription: String? = null,
    account: LedgerAccountMark? = null,
    transferTo: LedgerAccountMark? = null,
    installmentCurrent: Int? = null,
    installmentTotal: Int? = null,
    monthly: Boolean = false,
    yearly: Boolean = false,
) {
    val spoken = if (account != null && transferTo != null) {
        stringResource(Res.string.ledger_transfer_description, account.name, transferTo.name)
    } else {
        null
    }
    Layout(
        modifier = if (spoken == null) modifier else modifier.clearAndSetSemantics { contentDescription = spoken },
        content = {
            if (category != null) {
                val described = if (categoryDescription == null) {
                    Modifier
                } else {
                    Modifier.clearAndSetSemantics { contentDescription = categoryDescription }
                }
                SupportText(Modifier.slot(SlotId(Slot.Category, categoryMinWidth)).then(described), category)
            }
            if (account != null) {
                if (category != null && account.logoUrl == null) {
                    SupportText(Modifier.slot(SlotId(Slot.Separator)), SEPARATOR)
                }
                AccountMark(Modifier.slot(account.slotId(Slot.Account)), account)
            }
            if (transferTo != null) {
                Icon(
                    modifier = Modifier.size(markSize).slot(SlotId(Slot.Arrow)),
                    painter = painterResource(Res.drawable.ic_arrow_forward),
                    contentDescription = null,
                    tint = VelorTheme.colors.muted,
                )
                AccountMark(Modifier.slot(transferTo.slotId(Slot.TransferTo)), transferTo)
            }
            if (installmentCurrent != null && installmentTotal != null) {
                Box(modifier = Modifier.slot(SlotId(Slot.Repetition)).clearAndSetSemantics { }) {
                    InstallmentBadge(current = installmentCurrent, total = installmentTotal)
                }
            } else {
                Repetition(
                    modifier = Modifier.slot(SlotId(Slot.Repetition)),
                    current = null,
                    total = null,
                    monthly = monthly,
                    yearly = yearly,
                )
            }
            if (installmentCurrent != null && installmentTotal != null) {
                Box(modifier = Modifier.slot(SlotId(Slot.RepetitionCompact)).clearAndSetSemantics { }) {
                    InstallmentBadge(current = installmentCurrent, total = installmentTotal, showBar = false)
                }
                val description = stringResource(
                    Res.string.installment_marks_description,
                    filledMarks(installmentCurrent, installmentTotal),
                    installmentTotal,
                )
                Spacer(
                    modifier = Modifier.slot(SlotId(Slot.Announce)).semantics { contentDescription = description },
                )
            }
        },
        measurePolicy = SupportLinePolicy,
    )
}

private class SupportItem(val index: Int, val id: SlotId, measurable: IntrinsicMeasurable) {
    val natural = measurable.maxIntrinsicWidth(Constraints.Infinity)
}

private val nonFixedSlots = setOf(Slot.Repetition, Slot.RepetitionCompact, Slot.Announce)

private class Placed(val item: SupportItem, val width: Int) {
    val counted get() = item.id.slot != Slot.Announce
}

private fun Density.plan(measurables: List<IntrinsicMeasurable>, available: Int): List<Placed> {
    val items = measurables.mapIndexed { index, it -> SupportItem(index, it.parentData as SlotId, it) }
    val category = items.firstOrNull { it.id.slot == Slot.Category }
    val full = items.firstOrNull { it.id.slot == Slot.Repetition }
    val compact = items.firstOrNull { it.id.slot == Slot.RepetitionCompact }
    val shrinking = items.filter { it.id.shrinkMin != null && it.id.slot != Slot.Category }
    val fixed = items.filter { it.id.shrinkMin == null && it.id.slot !in nonFixedSlots }
    val gaps = (items.count { it.id.slot != Slot.RepetitionCompact && it.id.slot != Slot.Announce } - 1)
        .coerceAtLeast(0) * markGap.roundToPx()
    fun slotOf(item: SupportItem) = SupportLineSlot(item.natural, minOf(item.natural, item.id.shrinkMin!!.roundToPx()))
    val split = splitSupportLine(
        available = available,
        fixed = fixed.sumOf { it.natural } + gaps,
        repetition = full?.let { SupportLineSlot(it.natural, compact?.natural ?: it.natural) },
        accounts = shrinking.map(::slotOf),
        category = category?.let(::slotOf),
    )
    return items.mapNotNull { item ->
        when (item.id.slot) {
            Slot.Repetition -> Placed(item, item.natural).takeUnless { split.compactRepetition }
            Slot.RepetitionCompact -> Placed(item, item.natural).takeIf { split.compactRepetition }
            Slot.Announce -> Placed(item, 0)
            Slot.Category -> Placed(item, split.category)
            else -> Placed(item, split.accounts.getOrNull(shrinking.indexOf(item)) ?: item.natural)
        }
    }
}

private fun List<Placed>.totalWidth(gap: Int): Int =
    sumOf { it.width } + (count { it.counted } - 1).coerceAtLeast(0) * gap

private object SupportLinePolicy : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val gap = markGap.roundToPx()
        val available = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val placed = plan(measurables, available)
        val placeables = placed.map { measurables[it.item.index].measure(Constraints(maxWidth = it.width)) }
        val width = placed.totalWidth(gap).coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = (placeables.maxOfOrNull { it.height } ?: 0).coerceIn(constraints.minHeight, constraints.maxHeight)
        return layout(width, height) {
            var x = 0
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative(x, (height - placeable.height) / 2)
                if (placed[index].counted) x += placeable.width + gap
            }
        }
    }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        plan(measurables, Int.MAX_VALUE).totalWidth(markGap.roundToPx())

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        plan(measurables, 0).totalWidth(markGap.roundToPx())

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables.maxOfOrNull { it.maxIntrinsicHeight(Constraints.Infinity) } ?: 0

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables.maxOfOrNull { it.minIntrinsicHeight(Constraints.Infinity) } ?: 0
}

@Composable
internal fun Repetition(
    modifier: Modifier = Modifier,
    current: Int?,
    total: Int?,
    monthly: Boolean,
    showBar: Boolean = true,
    yearly: Boolean = false,
) {
    if (current != null && total != null) {
        InstallmentBadge(modifier = modifier, current = current, total = total, showBar = showBar)
    } else if (monthly) {
        Icon(
            modifier = modifier.size(markSize),
            painter = painterResource(Res.drawable.ic_recurrence),
            contentDescription = stringResource(
                if (yearly) Res.string.ledger_entry_yearly else Res.string.ledger_entry_monthly,
            ),
            tint = VelorTheme.colors.muted,
        )
    }
}

@Composable
internal fun AccountMark(modifier: Modifier = Modifier, mark: LedgerAccountMark) {
    when {
        mark.logoUrl == null -> SupportText(modifier = modifier, text = mark.name)
        mark.showName -> Row(
            modifier = modifier.clearAndSetSemantics { contentDescription = mark.name },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(markGap),
        ) {
            AccountLogo(name = mark.name, logoUrl = mark.logoUrl)
            SupportText(text = mark.name)
        }
        else -> AccountLogo(modifier = modifier, name = mark.name, logoUrl = mark.logoUrl)
    }
}

@Composable
internal fun AccountLogo(modifier: Modifier = Modifier, name: String, logoUrl: String) {
    val shape = RoundedCornerShape(VelorTheme.radius.tiny)
    Box(
        modifier = modifier
            .size(markSize)
            .clip(shape)
            .background(VelorTheme.colors.surface2, shape)
            .clearAndSetSemantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            modifier = Modifier.fillMaxSize(),
            url = logoUrl,
            contentScale = ContentScale.Fit,
            fallback = {
                Box(
                    modifier = Modifier.fillMaxSize().background(VelorTheme.colors.surface2),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = name.take(LETTERS).uppercase(),
                        variant = TextVariant.MonoSmall,
                        color = VelorTheme.colors.muted,
                        maxLines = 1,
                    )
                }
            },
        )
    }
}

@Composable
private fun SupportText(modifier: Modifier = Modifier, text: String) {
    Text(
        modifier = modifier,
        text = text,
        variant = TextVariant.Caption,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            LedgerSupportLine(
                category = "Mercado",
                account = LedgerAccountMark("Inter", null),
                installmentCurrent = 4,
                installmentTotal = 10,
            )
            LedgerSupportLine(
                category = "Assinaturas",
                account = LedgerAccountMark("Nubank", "https://x"),
                monthly = true,
            )
            LedgerSupportLine(
                account = LedgerAccountMark("Inter", null),
                transferTo = LedgerAccountMark("Nubank", null),
            )
            LedgerSupportLine(
                account = LedgerAccountMark("Inter", "https://x", showName = true),
                transferTo = LedgerAccountMark("Nubank", "https://y"),
            )
            listOf(220.dp, 260.dp).forEach { width ->
                LedgerSupportLine(
                    modifier = Modifier.width(width),
                    category = "Supermercado e padaria do bairro",
                    account = LedgerAccountMark("Banco Inter Empresas", null),
                    installmentCurrent = 4,
                    installmentTotal = 10,
                )
            }
        }
    }
}
