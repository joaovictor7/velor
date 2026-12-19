package app.velor.visual

import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import org.junit.Test

class Bloco13VisualTest : VisualTestBase("bloco13") {

    private fun topCategoryName(): String = runBlocking {
        val koin = VisualHarness.koin()
        val id = koin.get<IdGenerator>().categoryId(
            DefaultCategory.entries.first { it.flow == CategoryFlow.EXPENSE }.key,
        )
        koin.get<CategoryRepository>().observeAll().first().first { it.id == id }.name
    }

    private fun scrollDown() {
        val start = SystemClock.uptimeMillis()
        fun send(action: Int, y: Float, at: Long) {
            val event = MotionEvent.obtain(start, at, action, 360f, y, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            ua.injectInputEvent(event, true)
            event.recycle()
        }
        send(MotionEvent.ACTION_DOWN, 1000f, start)
        (1..10).forEach { step ->
            SystemClock.sleep(30)
            send(MotionEvent.ACTION_MOVE, 1000f - step * 70f, SystemClock.uptimeMillis())
        }
        send(MotionEvent.ACTION_UP, 300f, SystemClock.uptimeMillis())
        SystemClock.sleep(900)
    }

    @Test
    fun walk() {
        seed { sampleBlock13() }
        launch()
        waitFor("Início")
        scrollDown()
        shot("01-inicio-maior-gasto")
        tap("Maior gasto do mês")
        waitFor("Categorias")
        shot("02-analises-claro")
        tap("Fluxo")
        shot("03-fluxo")
        tap("Categorias")
        tap("Filtros")
        waitFor("Filtrar análises")
        shot("04-filtros")
        tap("Só confirmados")
        tap("Ver resultado")
        shot("05-filtrado")
        tap("Remover filtro Só confirmados")
        tap(topCategoryName())
        waitFor("Editar categoria")
        shot("06-detalhe-categoria")
        tap("Editar categoria")
        shot("07-editar-categoria")
        back()
        back()
        setTheme(Theme.DARK)
        setFontScale(1.3f)
        shot("08-analises-escuro-1.3x")
        setFontScale(1.0f)
        setTheme(Theme.LIGHT)
        setHideValues(true)
        shot("09-analises-ocultos")
        tap("Fluxo")
        shot("10-fluxo-ocultos")
        setHideValues(false)
        seed { clearFinance() }
        shot("11-vazio")
    }

    @Test
    fun profile() {
        seed { sampleBlock13() }
        launch()
        waitFor("Início")
        tap("Ajustes")
        tap("Perfil")
        waitFor("Alterar senha")
        shot("20-perfil")
        tap("Alterar senha")
        shot("21-trocar-senha")
        back()
        tap("Alterar e-mail")
        shot("22-trocar-email")
        back()
        tap("Excluir conta")
        shot("23-excluir-conta")
        back()
    }
}
