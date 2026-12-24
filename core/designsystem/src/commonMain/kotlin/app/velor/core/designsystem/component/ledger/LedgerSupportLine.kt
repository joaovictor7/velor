package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.asyncimage.AsyncImage
import app.velor.core.designsystem.component.progress.InstallmentBadge
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_arrow_forward
import app.velor.core.designsystem.resources.ic_recurrence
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

internal class LedgerAccountMark(val name: String, val logoUrl: String?, val showName: Boolean = false)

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
    val joined = category != null && account != null && account.logoUrl == null
    Row(
        modifier = if (spoken == null) modifier else modifier.clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(markGap),
    ) {
        if (installmentCurrent != null && installmentTotal != null) {
            InstallmentBadge(
                modifier = Modifier.padding(end = markGap),
                current = installmentCurrent,
                total = installmentTotal,
            )
        }
        if (category != null) {
            val described = if (categoryDescription == null) {
                Modifier
            } else {
                val words = if (joined) "$categoryDescription, ${account?.name}" else categoryDescription
                Modifier.clearAndSetSemantics { contentDescription = words }
            }
            SupportText(
                modifier = Modifier.weight(1f, fill = false).then(described),
                text = if (joined) "$category $SEPARATOR ${account?.name}" else category,
            )
        }
        if (account != null && !joined) {
            AccountMark(modifier = if (account.hasText) Modifier.weight(1f, fill = false) else Modifier, mark = account)
        }
        if (transferTo != null) {
            Icon(
                modifier = Modifier.size(markSize),
                painter = painterResource(Res.drawable.ic_arrow_forward),
                contentDescription = null,
                tint = VelorTheme.colors.muted,
            )
            AccountMark(
                modifier = if (transferTo.hasText) Modifier.weight(1f, fill = false) else Modifier,
                mark = transferTo,
            )
        }
        if (monthly) RecurrenceMark(yearly = yearly)
    }
}

private val LedgerAccountMark.hasText get() = logoUrl == null || showName

@Composable
internal fun Repetition(
    modifier: Modifier = Modifier,
    current: Int?,
    total: Int?,
    monthly: Boolean,
    yearly: Boolean = false,
) {
    if (current != null && total != null) {
        InstallmentBadge(modifier = modifier, current = current, total = total)
    } else if (monthly) {
        RecurrenceMark(modifier = modifier, yearly = yearly)
    }
}

@Composable
private fun RecurrenceMark(modifier: Modifier = Modifier, yearly: Boolean) {
    Icon(
        modifier = modifier.size(markSize),
        painter = painterResource(Res.drawable.ic_recurrence),
        contentDescription = stringResource(
            if (yearly) Res.string.ledger_entry_yearly else Res.string.ledger_entry_monthly,
        ),
        tint = VelorTheme.colors.muted,
    )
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
            LedgerSupportLine(
                category = "Supermercado e padaria do bairro",
                account = LedgerAccountMark("Banco Inter Empresas", null),
                installmentCurrent = 4,
                installmentTotal = 10,
            )
        }
    }
}
