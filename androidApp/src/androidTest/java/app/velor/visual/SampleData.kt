package app.velor.visual

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import kotlinx.datetime.LocalDate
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
