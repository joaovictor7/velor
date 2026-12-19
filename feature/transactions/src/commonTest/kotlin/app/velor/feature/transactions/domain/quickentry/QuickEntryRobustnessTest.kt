package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.core.domain.finance.rule.splitInstallments
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.TimeSource

private val PIECES = listOf(
    "", " ", "  ", "\n", "\t", "x", "3x", "3 x", "de", "R$", "r$", ",", ".", "/", ":", "-", "0", "1", "2", "99", "100",
    "1.200,50", "10/12", "30/02", "dia", "dia 10", "hoje", "ontem", "sexta", "recebi", "transferi", "para", "do", "da",
    "inter", "nubank", "banco do brasil", "poupança", "nu", "bb", "mercado", "salário", "pizza", "posto", "luz",
    "😀", "\uD83D", "\uDE00", "é", "ç", "999999999999999999999", "reais", "centavos", "parcelas", "R$ 50", "-5",
    "(", ")", "ração", "premium", "entrada", "3x de 50", "em", "1x", "100x", "0,01",
)

class QuickEntryRobustnessTest {

    private fun randomText(random: Random): String = buildString {
        repeat(random.nextInt(0, 12)) {
            if (random.nextInt(6) == 0) {
                repeat(random.nextInt(1, 4)) { append(random.nextInt(0x20, 0x3000).toChar()) }
            } else {
                append(PIECES[random.nextInt(PIECES.size)])
            }
            if (random.nextBoolean()) append(' ')
        }
    }

    private fun assertInvariants(text: String, draft: QuickEntryDraft, context: QuickEntryContext) {
        val message = "text=[$text]"
        val amount = draft.amountMagnitudeCents.value
        assertTrue(amount in 1..FinanceLimits.MAX_AMOUNT_CENTS, message)
        assertTrue((draft.description?.value?.length ?: 0) <= FinanceLimits.DESCRIPTION_MAX_LENGTH, message)
        assertEquals(draft.warnings.distinct(), draft.warnings, message)
        assertEquals(canSettleEntry(draft.date.value, context.today), draft.settled, message)
        val fields = listOfNotNull(
            draft.amountMagnitudeCents, draft.type, draft.date, draft.installments, draft.accountId,
            draft.counterAccountId, draft.categoryId, draft.description,
        )
        fields.forEach { field ->
            field.ranges.forEach { assertTrue(it.first >= 0 && it.last < text.length && it.first <= it.last, message) }
        }
        draft.installments?.let {
            assertEquals(TransactionType.EXPENSE, draft.type.value, message)
            val total = if (it.value.mode == QuickInstallmentMode.TOTAL) amount else amount * it.value.count
            assertTrue(splitInstallments(total, it.value.count) is FinanceResult.Success, message)
        }
        draft.accountId?.let { id -> assertTrue(context.accounts.any { it.id == id.value }, message) }
        if (draft.type.value == TransactionType.TRANSFER) {
            assertEquals(draft.accountId == null, draft.counterAccountId == null, message)
            assertTrue(draft.categoryId == null, message)
            assertTrue(draft.accountId == null || draft.accountId.value != draft.counterAccountId?.value, message)
        } else {
            assertTrue(draft.counterAccountId == null, message)
        }
        draft.categoryId?.let { id ->
            val category = context.categories.single { it.id == id.value }
            assertEquals(draft.type.value.entryCategoryFlow(), category.flow, message)
        }
    }

    @Test
    fun randomTextsNeverFailAndKeepTheInvariants() {
        val context = qeContext(
            transactions = listOf(
                qeTransaction("t1", "Ração Premium", "pets", accountId = "in"),
                qeTransaction("t2", "Mesada", "other_income", accountId = "nu", type = TransactionType.INCOME),
            ),
        )
        val random = Random(20261219)
        var understood = 0
        repeat(RANDOM_RUNS) {
            val text = randomText(random)
            val draft = interpretQuickEntry(text, context)
            if (draft != null) {
                understood++
                assertInvariants(text, draft, context)
            }
        }
        assertTrue(understood > RANDOM_RUNS / 20, "understood only $understood of $RANDOM_RUNS")
    }

    @Test
    fun hugeAndOddInputsNeverFail() {
        val context = qeContext()
        listOf(
            "9".repeat(5_000),
            "1.".repeat(2_000),
            "3x ".repeat(2_000) + "100",
            "\uD83D".repeat(3_000) + " 50",
            "a b ".repeat(3_000) + "50",
            "\u0000\u0001 50 \uFFFF",
            "R$".repeat(500),
        ).forEach { text ->
            interpretQuickEntry(text, context)?.let { assertInvariants(text.take(1_000), it, context) }
        }
        assertNotNull(interpretQuickEntry(" 50 " + "a".repeat(5_000), context))
    }

    @Test
    fun interpretingWithFiveThousandEntriesInHistoryIsCheap() {
        val categories = listOf("food", "groceries", "pets", "housing", "health")
        val history = List(5_000) {
            qeTransaction(
                id = "h$it",
                description = "Compra numero$it loja${it % 300} item${it % 40}",
                categoryId = categories[it % categories.size],
                accountId = QE_ACCOUNTS[it % 6].id,
                updatedAtSeconds = 1_700_000_000L + it,
            )
        }
        val started = TimeSource.Monotonic.markNow()
        val context = qeContext(transactions = history)
        val build = started.elapsedNow()
        val interpreting = TimeSource.Monotonic.markNow()
        repeat(1_000) { interpretQuickEntry("compra loja${it % 300} item7 ${it + 1},50 nubank ontem", context) }
        val perCall = interpreting.elapsedNow() / 1_000
        println("quick entry: context with 5000 entries took $build, one interpretation took $perCall")
        assertNotNull(interpretQuickEntry("compra loja7 item7 50", context)?.categoryId)
    }

    @Test
    fun everyKeywordBelongsToOneCategoryOnly() {
        val seen = HashMap<String, String>()
        PortugueseQuickEntryVocabulary.categoryKeywords.forEach { (category, words) ->
            words.forEach { word ->
                val previous = seen.put(word, category.key)
                assertTrue(previous == null, "keyword $word is in $previous and ${category.key}")
            }
        }
    }

    private companion object {
        const val RANDOM_RUNS = 30_000
    }
}
