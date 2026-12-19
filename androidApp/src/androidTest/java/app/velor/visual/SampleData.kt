package app.velor.visual

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import kotlinx.datetime.LocalDate
import kotlinx.coroutines.flow.first
import org.koin.core.Koin
import kotlin.time.Instant

/**
 * Example data, written through the real repositories into the database of the fictional user. Each block adds its
 * own function here (for example `Koin.sampleTransactions()`) and calls it with `seed { sampleAccounts() }`.
 */
suspend fun Koin.sampleAccounts() {
    val accounts = get<FinancialAccountRepository>()
    val now = Instant.fromEpochMilliseconds(1_781_000_000_000)
    listOf(
        Triple("visual-acc-1", "Conta corrente", AccountKind.CHECKING),
        Triple("visual-acc-2", "Carteira", AccountKind.CASH),
    ).forEachIndexed { index, (id, name, kind) ->
        accounts.upsert(
            FinancialAccount(
                id = id,
                name = name,
                sigla = name.take(2).uppercase(),
                kind = kind,
                openingBalanceCents = 250_000L * (index + 1),
                openingDate = LocalDate(2026, 6, 1),
                createdAt = now,
                updatedAt = now,
            )
        )
    }
}

/**
 * Accounts of the accounts block: normal, negative, archived and outside the total (the last one without entries, so
 * it can be deleted; the normal one has an adjustment entry, so it can only be archived).
 */
suspend fun Koin.sampleBlock4Accounts() {
    val accounts = get<FinancialAccountRepository>()
    val transactions = get<app.velor.core.domain.finance.repository.FinancialTransactionRepository>()
    val now = Instant.fromEpochMilliseconds(1_781_000_000_000)
    fun account(
        id: String,
        name: String,
        sigla: String,
        kind: AccountKind,
        cents: Long,
        includeInTotal: Boolean = true,
        archived: Boolean = false,
        ispb: String? = null,
    ) = FinancialAccount(
        id = id,
        name = name,
        sigla = sigla,
        kind = kind,
        openingBalanceCents = cents,
        openingDate = LocalDate(2026, 6, 1),
        includeInTotal = includeInTotal,
        institutionIspb = ispb,
        archivedAt = if (archived) now else null,
        createdAt = now,
        updatedAt = now,
    )
    clearFinance()
    listOf("b4-normal", "b4-negative", "b4-archived", "b4-outside", "b4-big").forEach { accounts.restore(it, now) }
    transactions.restore("b4-adjust", now)
    accounts.upsertAll(
        listOf(
            account("b4-normal", "Conta corrente", "CC", AccountKind.CHECKING, 428_750L, ispb = "60701190"),
            account("b4-negative", "Cartao Nubank", "NU", AccountKind.OTHER, -35_000L),
            account("b4-archived", "Poupanca antiga", "PA", AccountKind.SAVINGS, 120_000L, archived = true),
            account("b4-outside", "Reserva da familia", "RF", AccountKind.SAVINGS, 800_000L, includeInTotal = false),
            account("b4-big", "Cartao grande", "CG", AccountKind.OTHER, -123_456_789L),
        ),
    )
    transactions.upsert(
        app.velor.core.domain.finance.model.FinancialTransaction(
            id = "b4-adjust",
            type = app.velor.core.domain.finance.model.TransactionType.ADJUSTMENT,
            amountCents = 1_000L,
            date = LocalDate(2026, 6, 2),
            settledOn = LocalDate(2026, 6, 2),
            accountId = "b4-normal",
            createdAt = now,
            updatedAt = now,
        ),
    )
}

/** Removes every account and transaction of the fictional user, so each test starts from the data it seeds. */
suspend fun Koin.clearFinance() {
    val accounts = get<FinancialAccountRepository>()
    val transactions = get<app.velor.core.domain.finance.repository.FinancialTransactionRepository>()
    val now = Instant.fromEpochMilliseconds(1_781_000_000_000)
    transactions.observeAll().first().forEach { transactions.delete(it.id, now) }
    accounts.observeAll().first().forEach { accounts.delete(it.id, now) }
}
