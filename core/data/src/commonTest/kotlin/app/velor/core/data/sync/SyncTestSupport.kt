package app.velor.core.data.sync

import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.sync.ServerDecision
import app.velor.core.domain.finance.sync.SyncIds
import app.velor.core.domain.finance.sync.SyncSnapshot
import app.velor.core.domain.finance.usecase.SyncNowUseCase
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakePrincipalCurrencySync
import app.velor.core.testing.finance.FakeSyncLocalStore
import app.velor.core.testing.finance.FakeSyncRemote
import app.velor.core.testing.finance.FakeSyncServer
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

internal fun at(millis: Long) = Instant.fromEpochMilliseconds(millis)

internal fun category(
    id: String,
    name: String = "Category $id",
    systemKey: String? = null,
    created: Long = 1,
    updated: Long = created,
) = Category(id, name, "CA", CategoryFlow.EXPENSE, systemKey, at(created), at(updated))

internal fun account(id: String, name: String = "Account $id", created: Long = 1, updated: Long = created) =
    FinancialAccount(
        id = id, name = name, sigla = "AC", kind = AccountKind.CHECKING, openingBalanceCents = 0,
        openingDate = LocalDate(2026, 1, 1), createdAt = at(created), updatedAt = at(updated),
    )

internal fun occurrence(id: String, created: Long = 1, updated: Long = created) = FinancialTransaction(
    id = id, type = TransactionType.EXPENSE, amountCents = -100, date = LocalDate(2026, 6, 10), accountId = "a",
    categoryId = "c", seriesId = "s", occurrenceMonth = YearMonth(2026, 6), createdAt = at(created),
    updatedAt = at(updated),
)

internal class PrefixedIds(private val prefix: String) : IdGenerator {
    private var counter = 0

    override fun newId() = "$prefix-${++counter}"

    override fun categoryId(systemKey: String) = "category-$systemKey"

    override fun occurrenceId(seriesId: String, month: YearMonth) = "$seriesId@$month"
}

internal class SyncDevice(server: FakeSyncServer, name: String = "device", userId: String = "user-1") {
    val clock = FakeFinanceClock(now = at(1_000_000))
    val store = FakeSyncLocalStore(userId)
    val remote = FakeSyncRemote(server)
    val preference = FakePrincipalCurrencySync(userId)
    val log = mutableListOf<String>()
    var occurrencesCompleted = 0
    var online = true
    val generation = MutableStateFlow(1L)

    var applies = 0

    private val counted = object : SyncLocalStore by store {
        override suspend fun <R> applyFromServer(
            owner: StorageOwner,
            ids: SyncIds,
            decide: (SyncSnapshot) -> ServerDecision<R>,
        ): R? {
            applies++
            return store.applyFromServer(owner, ids, decide)
        }
    }

    val engine = SyncNowUseCase(counted, remote, preference, clock, PrefixedIds(name), { online }, generation) {
        log += "complete"
        occurrencesCompleted++
    }

    suspend fun sync() = engine()

    fun observePending() = engine.observePending()
}
