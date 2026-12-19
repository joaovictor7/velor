package app.velor.visual

import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Test
import kotlin.time.Instant

class Bloco10bVisualTest : VisualTestBase("bloco10b") {

    private val now = Instant.fromEpochMilliseconds(1_781_000_000_000)

    @After
    fun cleanUp() {
        setHideValues(false)
    }

    private fun account(id: String, name: String, cents: Long) = FinancialAccount(
        id = id, name = name, sigla = "XX", kind = AccountKind.CHECKING, openingBalanceCents = cents,
        openingDate = LocalDate(2026, 1, 1), createdAt = now, updatedAt = now,
    )

    private fun open(ready: String = "Saldo em contas") {
        launch()
        waitFor(ready)
        android.os.SystemClock.sleep(1_200)
    }

    private fun scrollDown() {
        shell("input swipe 360 1000 360 250 300")
        android.os.SystemClock.sleep(700)
    }

    @Test
    fun a_full() {
        seed { sampleBlock7() }
        open()
        shot("01-full")
        scrollDown()
        shot("01b-full-scrolled")
    }

    @Test
    fun b_empty_month() {
        seed {
            clearFinance()
            val repository = get<FinancialAccountRepository>()
            repository.restore("b10-only", now)
            repository.upsert(account("b10-only", "Conta corrente", 250_000L))
        }
        open()
        shot("02-empty")
    }

    @Test
    fun c_no_account() {
        seed { clearFinance() }
        open("Nenhuma conta ainda")
        shot("03-no-account")
    }

    @Test
    fun d_hidden() {
        seed { sampleBlock7() }
        setHideValues(true)
        open("Saldo em contas")
        shot("04-hidden")
    }

    @Test
    fun e_dark() {
        seed { sampleBlock7() }
        setTheme(Theme.DARK)
        open()
        shot("05-dark")
        scrollDown()
        shot("05b-dark-scrolled")
    }

    @Test
    fun f_font_1_3() {
        seed { sampleBlock7() }
        setFontScale(1.3f)
        open()
        shot("06-font-1-3")
        scrollDown()
        shot("06b-font-1-3-scrolled")
    }

    @Test
    fun g_long_values() {
        seed {
            sampleBlock7()
            val repository = get<FinancialAccountRepository>()
            repository.restore("b10-big", now)
            repository.upsert(account("b10-big", "Conta com um nome bem comprido para testar", -98_765_432_100L))
        }
        open()
        shot("07-long-values")
        scrollDown()
        shot("07b-long-values-scrolled")
    }

    @Test
    fun h_pay_and_navigation() {
        seed { sampleBlock7() }
        open()
        tap("Marcar Internet como pago")
        waitFor("Marcado como pago")
        shot("08-paid-toast")
        tap("Desfazer")
        android.os.SystemClock.sleep(1_000)
        shot("08b-undone")
        tap("Régua do mês: abrir o extrato de hoje. 3 dias com pendência")
        android.os.SystemClock.sleep(1_500)
        shot("09-ruler-opens-ledger")
        back()
        waitFor("Saldo em contas")
        tap("Ajustes")
        android.os.SystemClock.sleep(1_000)
        shot("10-settings")
    }
}
