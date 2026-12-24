package app.velor.core.designsystem.component.toast

import app.velor.core.designsystem.component.toast.enums.ToastKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class ToastStateTest {

    private val state = ToastState()

    @Test
    fun aConfirmationWithNoActionLeavesSooner() {
        state.show(message = "Salvo", kind = ToastKind.Success)

        assertEquals(2.seconds, state.current?.duration)
    }

    @Test
    fun aSuccessThatCanBeUndoneStaysLonger() {
        state.show(message = "Pago", kind = ToastKind.Success, actionLabel = "Desfazer", onAction = {})

        assertEquals(4.seconds, state.current?.duration)
    }

    @Test
    fun informationAndErrorsStayLonger() {
        listOf(ToastKind.Info, ToastKind.Error).forEach { kind ->
            state.show(message = "Aviso", kind = kind)

            assertEquals(4.seconds, state.current?.duration, kind.name)
        }
    }
}
