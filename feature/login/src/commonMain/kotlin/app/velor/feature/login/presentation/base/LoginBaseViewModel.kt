package app.velor.feature.login.presentation.base

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.screen.ScreenAnalytic
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.util.AsyncTaskUtils
import kotlinx.coroutines.launch

internal abstract class LoginBaseViewModel(
    private val analyticSender: AnalyticSender,
    private val screenAnalytic: ScreenAnalytic,
    protected val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel() {

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(screenAnalytic))
            }
        }
    }
}
