package app.velor.feature.accounts.presentation

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

internal val TEST_NOW = Instant.fromEpochSeconds(1_700_000_000)
internal val TEST_TODAY = LocalDate(2026, 6, 15)

internal val ITAU = Institution("60701190", 341, "Itaú", "Itaú Unibanco S.A.", "https://logos.test/itau.svg")
internal val NUBANK = Institution("18236120", 260, "Nubank", "Nu Pagamentos S.A.", null)
internal val INTER = Institution("00416968", 77, "Inter", "Banco Inter S.A.", null)
internal val CAIXA = Institution("00360305", 104, "Caixa", "Caixa Econômica Federal", null)
internal val SANTANDER = Institution("90400888", 33, "Santander", "Banco Santander S.A.", null)

internal val BRADESCO = Institution("60746948", 237, "Bradesco", "Banco Bradesco S.A.", null)

internal fun testAccount(
    id: String,
    name: String = "Conta $id",
    sigla: String = "CA",
    kind: AccountKind = AccountKind.CHECKING,
    currency: String = "BRL",
    openingBalanceCents: Long = 0L,
    includeInTotal: Boolean = true,
    archived: Boolean = false,
    settleInstallmentsFrom: LocalDate? = null,
    statementClosingDay: Int? = settleInstallmentsFrom?.let { 31 },
    institutionIspb: String? = null,
) = FinancialAccount(
    id = id,
    name = name,
    sigla = sigla,
    kind = kind,
    currency = currency,
    openingBalanceCents = openingBalanceCents,
    openingDate = LocalDate(2026, 1, 1),
    includeInTotal = includeInTotal,
    settleInstallmentsFrom = settleInstallmentsFrom,
    statementClosingDay = statementClosingDay,
    institutionIspb = institutionIspb,
    archivedAt = if (archived) TEST_NOW else null,
    createdAt = TEST_NOW,
    updatedAt = TEST_NOW,
)

internal fun testTransaction(
    id: String,
    accountId: String,
    amountCents: Long = -1_000L,
    date: LocalDate = TEST_TODAY,
    settled: Boolean = true,
) = FinancialTransaction(
    id = id,
    type = TransactionType.EXPENSE,
    amountCents = amountCents,
    date = date,
    settled = settled,
    accountId = accountId,
    categoryId = "c",
    createdAt = TEST_NOW,
    updatedAt = TEST_NOW,
)
