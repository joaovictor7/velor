package app.velor.visual

import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.model.lastaccess.LastAccessEntry
import app.velor.core.domain.model.lastaccess.LastAccessSnapshot
import app.velor.core.domain.repository.LastAccessSnapshotRepository
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.yearMonth
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.time.Clock

class Bloco10aVisualTest : VisualTestBase("bloco10a") {

    private val repository get() = VisualHarness.koin().get<LastAccessSnapshotRepository>()

    @Before
    fun prepare() {
        val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        val month = today.yearMonth
        val shares = List(month.numberOfDays) { (it * 37 % 101) }
        runBlocking {
            repository.save(
                LastAccessSnapshot(
                    userId = "visual-test-user",
                    month = month,
                    today = today.day,
                    entries = listOf(
                        LastAccessEntry(today.day, "NU", "Supermercado Bairro", type = TransactionType.EXPENSE),
                        LastAccessEntry(today.day, "NU", "Salário", type = TransactionType.INCOME),
                        LastAccessEntry(maxOf(1, today.day - 1), "IT", "Farmácia", type = TransactionType.EXPENSE),
                        LastAccessEntry(maxOf(1, today.day - 2), "IT", "Restaurante com nome bem comprido", type = TransactionType.EXPENSE),
                        LastAccessEntry(1, "NU", "Reserva para a viagem", type = TransactionType.TRANSFER),
                    ),
                    spendingShares = shares,
                ),
            )
        }
        VisualHarness.auth.signOutLocal()
    }

    @After
    fun cleanUp() {
        runBlocking { repository.clear() }
        VisualHarness.auth.signInLocal()
    }

    private fun open() {
        launch()
        waitFor("Entrar")
        android.os.SystemClock.sleep(2_500)
    }

    @Test
    fun a_light() {
        open()
        shot("01-light")
    }

    @Test
    fun b_dark() {
        setTheme(Theme.DARK)
        open()
        shot("02-dark")
    }

    @Test
    fun c_font_1_3() {
        setFontScale(1.3f)
        open()
        shot("03-font-1-3")
    }

    @Test
    fun d_hidden_values() {
        setHideValues(true)
        open()
        shot("04-hidden")
        setHideValues(false)
    }
}
