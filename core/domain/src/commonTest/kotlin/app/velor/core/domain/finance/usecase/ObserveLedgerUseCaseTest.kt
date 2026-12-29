package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.FinanceStorageUnavailableException
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class ObserveLedgerUseCaseTest {

    private class Probe<T>(private val source: () -> Flow<T>) {
        var started = 0
        var active = 0

        fun flow(): Flow<T> = source().onStart {
            started++
            active++
        }.onCompletion { active-- }
    }

    private class ProbedAccounts(private val inner: FinancialAccountRepository) : FinancialAccountRepository by inner {
        var failure: Throwable? = null
        val probe = Probe { failure?.let { error -> flow { throw error } } ?: inner.observeAll() }

        override fun observeAll(): Flow<List<FinancialAccount>> = probe.flow()
    }

    private class ProbedTransactions(private val inner: FinancialTransactionRepository) :
        FinancialTransactionRepository by inner {
        val probe = Probe { inner.observeAll() }

        override fun observeAll(): Flow<List<FinancialTransaction>> = probe.flow()
    }

    private val accounts = ProbedAccounts(FakeFinanceAccounts.of(account(id = "a")))
    private val transactions = ProbedTransactions(FakeFinancialTransactionRepository())
    private val clock = FakeFinanceClock(today = TODAY)

    private val readings = FakeLedgerReadingRepository(accounts, transactions)

    private fun TestScope.useCase(
        generation: MutableStateFlow<Long> = MutableStateFlow(0L),
        refused: Flow<Set<String>> = MutableStateFlow(emptySet()),
    ) = ObserveLedgerUseCase(
        readings = readings,
        clock = clock,
        dispatcher = StandardTestDispatcher(testScheduler),
        generation = generation,
        idleTimeout = 5.seconds,
        refusedIds = refused,
    )

    private fun TestScope.collect(useCase: ObserveLedgerUseCase, into: MutableList<Ledger>): Job =
        backgroundScope.launch { useCase().collect { into += it } }

    @Test
    fun `GIVEN unsent transactions WHEN the server refuses one THEN the ledger flags only the ones a run can send`() =
        runTest {
            val refused = MutableStateFlow(emptySet<String>())
            val ledgers = mutableListOf<Ledger>()
            val first = transaction(id = "t1")
            val second = transaction(id = "t2")
            FakeTransactionWriter.write(transactions, first)
            FakeTransactionWriter.write(transactions, second)
            readings.unsentTransactionIds.value = setOf("t1", "t2")
            collect(useCase(refused = refused), ledgers)
            runCurrent()

            assertTrue(ledgers.last().isUnsent(first) && ledgers.last().isUnsent(second))

            refused.value = setOf("t2")
            runCurrent()

            assertTrue(ledgers.last().isUnsent(first))
            assertFalse(ledgers.last().isUnsent(second))
        }

    @Test
    fun `GIVEN unsent accounts WHEN the server refuses one THEN the ledger flags only the ones a run can send`() =
        runTest {
            val refused = MutableStateFlow(emptySet<String>())
            val ledgers = mutableListOf<Ledger>()
            val other = account(id = "b")
            accounts.upsert(other)
            readings.unsentAccountIds.value = setOf("a", "b")
            collect(useCase(refused = refused), ledgers)
            runCurrent()

            assertTrue(ledgers.last().accounts.all { ledgers.last().isUnsent(it) })

            refused.value = setOf("b")
            runCurrent()

            assertEquals(setOf("a"), ledgers.last().unsentAccountIds)
            assertFalse(ledgers.last().isUnsent(other))
        }

    @Test
    fun `GIVEN several collectors WHEN a write happens THEN accounts and transactions are read once`() = runTest {
        val useCase = useCase()
        val lists = List(3) { mutableListOf<Ledger>() }
        lists.forEach { collect(useCase, it) }
        runCurrent()

        assertEquals(1, accounts.probe.started)
        assertEquals(1, transactions.probe.started)
        assertTrue(lists.all { it.size == 1 })

        FakeTransactionWriter.write(transactions, transaction(id = "t1"))
        runCurrent()

        assertEquals(1, transactions.probe.started)
        assertTrue(lists.all { it.size == 2 && it.last().transactions.size == 1 })
        assertTrue(lists.all { it.last() === lists[0].last() })
    }

    @Test
    fun `GIVEN the date changes WHEN collecting THEN every collector gets a ledger of the new day`() = runTest {
        val useCase = useCase()
        val first = mutableListOf<Ledger>()
        val second = mutableListOf<Ledger>()
        collect(useCase, first)
        collect(useCase, second)
        runCurrent()

        clock.today = LocalDate(2026, 6, 16)
        runCurrent()

        assertEquals(LocalDate(2026, 6, 16), first.last().today)
        assertEquals(LocalDate(2026, 6, 16), second.last().today)
        assertEquals(1, accounts.probe.started)
    }

    @Test
    fun `GIVEN the database changes WHEN the new one is not read yet THEN nothing of the previous one is delivered`() =
        runTest {
            val generation = MutableStateFlow(1L)
            val gate = MutableStateFlow(true)
            val owner = MutableStateFlow(listOf(account(id = "of-a")))
            val gated = object : FinancialAccountRepository by accounts {
                override fun observeAll(): Flow<List<FinancialAccount>> =
                    gate.flatMapLatest { open -> if (open) owner else emptyFlow() }
            }
            val useCase = ObserveLedgerUseCase(
                FakeLedgerReadingRepository(gated, transactions),
                clock,
                StandardTestDispatcher(testScheduler),
                generation,
                5.seconds,
            )
            val seen = mutableListOf<Ledger>()
            collect(useCase, seen)
            runCurrent()
            assertEquals(listOf("of-a"), seen.last().accounts.map { it.id })

            gate.value = false
            generation.value = 2L
            runCurrent()
            val late = mutableListOf<Ledger>()
            collect(useCase, late)
            runCurrent()

            assertEquals(1, seen.size)
            assertTrue(late.isEmpty())

            owner.value = listOf(account(id = "of-b"))
            gate.value = true
            runCurrent()

            assertEquals(listOf("of-b"), seen.last().accounts.map { it.id })
            assertEquals(listOf("of-b"), late.single().accounts.map { it.id })
            assertTrue(seen.drop(1).none { ledger -> ledger.accounts.any { it.id == "of-a" } })
        }

    @Test
    fun `GIVEN a read error WHEN collecting again THEN the error reaches every collector and the retry reads anew`() =
        runTest {
            val useCase = useCase()
            val errors = mutableListOf<Throwable>()
            accounts.failure = IllegalStateException("disk")
            repeat(2) {
                backgroundScope.launch { useCase().catch { errors += it }.collect {} }
            }
            runCurrent()

            assertEquals(2, errors.size)
            assertIs<IllegalStateException>(errors.first())

            accounts.failure = null
            val retried = mutableListOf<Ledger>()
            collect(useCase, retried)
            runCurrent()

            assertEquals(1, retried.size)
        }

    @Test
    fun `GIVEN a failed read WHEN a new collector arrives THEN it does not get the old error`() =
        runTest {
            val useCase = useCase()
            accounts.failure = IllegalStateException("disk")
            val holder = backgroundScope.launch { val _ = runCatching { useCase().collect {} } }
            runCurrent()
            accounts.failure = null

            val retried = mutableListOf<Ledger>()
            var error: Throwable? = null
            backgroundScope.launch { useCase().catch { error = it }.collect { retried += it } }
            runCurrent()

            assertEquals(null, error)
            assertEquals(1, retried.size)
            holder.cancel()
        }

    @Test
    fun `GIVEN no collector WHEN the idle time passes THEN the read stops and a new collector reads again`() = runTest {
        val useCase = useCase()
        val job = collect(useCase, mutableListOf())
        runCurrent()
        assertEquals(1, accounts.probe.active)

        job.cancel()
        runCurrent()
        advanceTimeBy(4.seconds)
        runCurrent()
        assertEquals(1, accounts.probe.active)

        advanceTimeBy(2.seconds)
        runCurrent()
        assertEquals(0, accounts.probe.active)
        assertEquals(0, transactions.probe.active)

        val again = mutableListOf<Ledger>()
        collect(useCase, again)
        runCurrent()

        assertEquals(2, accounts.probe.started)
        assertEquals(1, again.size)
    }

    @Test
    fun `GIVEN a collector returns before the idle time THEN the read goes on and delivers at once`() = runTest {
        val useCase = useCase()
        collect(useCase, mutableListOf()).cancel()
        runCurrent()
        advanceTimeBy(3.seconds)
        val again = mutableListOf<Ledger>()
        collect(useCase, again)
        runCurrent()
        advanceTimeBy(10.seconds)
        runCurrent()

        assertEquals(1, accounts.probe.started)
        assertEquals(1, accounts.probe.active)
        assertEquals(1, again.size)
    }

    private class Resume {
        val accounts = FakeFinancialAccountRepository()
        val transactions = FakeFinancialTransactionRepository()
        val readings = FakeLedgerReadingRepository(accounts, transactions)
        val syncing = MutableStateFlow(false)
        var stored: Boolean? = null
        var storageClosed = false
        val seen = mutableListOf<Ledger?>()
    }

    private fun TestScope.resumeUseCase(resume: Resume) = ObserveLedgerUseCase(
        readings = resume.readings,
        clock = clock,
        dispatcher = StandardTestDispatcher(testScheduler),
        generation = MutableStateFlow(0L),
        idleTimeout = 5.seconds,
        resumeSync = resume.syncing,
        hasRecords = {
            if (resume.storageClosed) throw FinanceStorageUnavailableException(FinanceStorageState.Opening)
            resume.stored ?: resume.accounts.observeAll().first().isNotEmpty()
        },
    )

    private fun TestScope.collectUnlessSyncing(resume: Resume, useCase: ObserveLedgerUseCase = resumeUseCase(resume)) {
        backgroundScope.launch { useCase.observeUnlessSyncing().collect { resume.seen += it } }
        runCurrent()
    }

    private fun Resume.accountsSeen() = seen.map { ledger -> ledger?.accounts?.map { it.id } }

    @Test
    fun `GIVEN an empty ledger WHEN a return run brings data THEN it is null until the run ends with it`() = runTest {
        val resume = Resume()
        collectUnlessSyncing(resume)

        resume.syncing.value = true
        runCurrent()
        resume.accounts.upsert(account(id = "a"))
        runCurrent()
        resume.transactions.upsert(transaction(id = "t1"))
        runCurrent()
        assertEquals(listOf(emptyList(), null), resume.accountsSeen())

        resume.syncing.value = false
        runCurrent()

        assertEquals(listOf(emptyList(), null, listOf("a")), resume.accountsSeen())
        assertEquals(1, resume.seen.last()?.transactions?.size)
    }

    @Test
    fun `GIVEN a really empty account WHEN the return run ends THEN the empty ledger is released`() = runTest {
        val resume = Resume()
        collectUnlessSyncing(resume)

        resume.syncing.value = true
        runCurrent()
        resume.syncing.value = false
        runCurrent()

        assertEquals(listOf(emptyList(), null, emptyList()), resume.accountsSeen())
    }

    @Test
    fun `GIVEN records not read yet WHEN the run ends THEN it stays null until the ledger has them`() = runTest {
        val resume = Resume()
        resume.syncing.value = true
        collectUnlessSyncing(resume)

        resume.stored = true
        resume.syncing.value = false
        runCurrent()
        assertEquals(listOf<List<String>?>(null), resume.accountsSeen())

        resume.accounts.upsert(account(id = "a"))
        runCurrent()

        assertEquals(listOf(null, listOf("a")), resume.accountsSeen())
    }

    @Test
    fun `GIVEN a storage closed when the run ends WHEN it is read THEN the ledger is released`() = runTest {
        val resume = Resume()
        resume.syncing.value = true
        collectUnlessSyncing(resume)

        resume.storageClosed = true
        resume.syncing.value = false
        runCurrent()

        assertEquals(listOf(null, emptyList()), resume.accountsSeen())
    }

    @Test
    fun `GIVEN data WHEN a return run happens THEN it is never null`() = runTest {
        val resume = Resume()
        resume.accounts.upsert(account(id = "a"))
        collectUnlessSyncing(resume)

        resume.syncing.value = true
        runCurrent()
        resume.accounts.upsert(account(id = "b"))
        runCurrent()
        resume.syncing.value = false
        runCurrent()

        assertEquals(listOf(listOf("a"), listOf("a", "b")), resume.accountsSeen())
    }

    @Test
    fun `GIVEN data WHEN the last account is deleted during a run THEN it is not null`() = runTest {
        val resume = Resume()
        resume.accounts.upsert(account(id = "a"))
        collectUnlessSyncing(resume)
        resume.syncing.value = true
        runCurrent()

        resume.accounts.delete("a", Instant.fromEpochMilliseconds(5))
        runCurrent()

        assertEquals(listOf(listOf("a"), emptyList()), resume.accountsSeen())
    }

    @Test
    fun `GIVEN a run in progress WHEN a collector joins an empty ledger THEN it starts null`() = runTest {
        val resume = Resume()
        val useCase = resumeUseCase(resume)
        backgroundScope.launch { useCase().collect {} }
        resume.syncing.value = true
        runCurrent()

        collectUnlessSyncing(resume, useCase)

        assertEquals(listOf<List<String>?>(null), resume.accountsSeen())
    }

    @Test
    fun `GIVEN a run in progress WHEN a collector joins a ledger with data THEN it gets the data`() = runTest {
        val resume = Resume()
        resume.accounts.upsert(account(id = "a"))
        val useCase = resumeUseCase(resume)
        backgroundScope.launch { useCase().collect {} }
        resume.syncing.value = true
        runCurrent()

        collectUnlessSyncing(resume, useCase)

        assertEquals(listOf<List<String>?>(listOf("a")), resume.accountsSeen())
    }
}

private object FakeFinanceAccounts {
    fun of(vararg accounts: FinancialAccount) = FakeFinancialAccountRepository(accounts.toList())
}

private object FakeTransactionWriter {
    suspend fun write(repository: FinancialTransactionRepository, transaction: FinancialTransaction) =
        repository.upsert(transaction)
}
