package app.velor.core.designsystem.di

import app.velor.core.analytic.event.ErrorAnalyticEvent
import app.velor.core.analytic.screen.ScreenAnalytic
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.designsystem.component.toast.ToastCenter
import org.koin.dsl.module

val coreDesignSystemModule = module {
    single {
        val analyticSender = get<AnalyticSender>()
        ToastCenter(
            reportFailure = { errorType ->
                analyticSender.sendErrorEvent(
                    ErrorAnalyticEvent(IllegalStateException("Toast action failed: $errorType"), ToastScreenAnalytic),
                )
            },
        )
    }
}

private object ToastScreenAnalytic : ScreenAnalytic {
    override val feature = "designsystem"
    override val screen = "toast"
}
