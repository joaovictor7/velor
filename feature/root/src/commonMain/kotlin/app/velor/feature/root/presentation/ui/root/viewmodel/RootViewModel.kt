package app.velor.feature.root.presentation.ui.root.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.SignOutUseCase
import app.velor.core.router.enums.NavigationMode
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.root.analytic.event.RootEventAnalytic
import app.velor.feature.root.presentation.enums.NavigationFeature
import app.velor.feature.root.presentation.model.BottomFeatureNavigationModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class RootViewModel(
    private val analyticSender: AnalyticSender,
    private val navGraphs: List<RootFeatureNavGraph>,
    private val signOutUseCase: SignOutUseCase,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<RootUiState>, UiEvent<RootUiEvent>, RootIntentReceiver {

    private val bottomNavigationFeaturesOrder = mutableListOf<NavigationFeature>()
    private var firstBottomNavigationFeature: NavigationFeature? = null

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(RootUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<RootUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    init {
        iniUiState()
    }

    override fun backHandler() {
        if (bottomNavigationFeaturesOrder.size <= 1) return
        val navigationBottomFeature =
            bottomNavigationFeaturesOrder[bottomNavigationFeaturesOrder.lastIndex.dec()]
        bottomNavigationFeaturesOrder.removeLastOrNull()
        updateBackEnabled()
        _uiEvent.emitEvent(
            RootUiEvent.NavigateToBottomFeature(
                NavigationModel(
                    navigationBottomFeature.navKey,
                    NavigationMode.SAVE_SCREEN_STATE
                )
            )
        )
    }

    override fun signOut() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                signOutUseCase()
            }
        }
    }

    override fun navigateToFeature(navigationFeature: NavigationFeature) {
        sendNavigateToFeatureAnalytic(navigationFeature)
        navigateToBottomFeature(navigationFeature)
    }

    override fun currentScreenObservable(currentRoute: NavKey?) {
        val bottomNavigationFeature = NavigationFeature.bottomNavigationFeatures
            .firstOrNull { currentRoute == it.navKey }
        bottomNavigationFeature?.let {
            _uiState.update { it.setSelectedBottomNavigationFeature(bottomNavigationFeature) }
        }
    }

    private fun iniUiState() {
        val bottomNavigationFeatures = getBottomNavigationFeatures()
        _uiState.update {
            it.initUiState(
                firstBottomNavigationFeature?.navKey,
                navGraphs,
                bottomNavigationFeatures,
            )
        }
    }

    private fun updateBackEnabled() {
        _uiState.update { it.setBackEnabled(bottomNavigationFeaturesOrder.size > 1) }
    }

    private fun navigateToBottomFeature(navigationFeature: NavigationFeature) {
        if (firstBottomNavigationFeature == navigationFeature) {
            bottomNavigationFeaturesOrder.clear()
        } else {
            bottomNavigationFeaturesOrder.remove(navigationFeature)
        }
        bottomNavigationFeaturesOrder.add(navigationFeature)
        updateBackEnabled()
        _uiEvent.emitEvent(
            RootUiEvent.NavigateToBottomFeature(
                NavigationModel(navigationFeature.navKey, NavigationMode.SAVE_SCREEN_STATE)
            )
        )
    }

    private fun getBottomNavigationFeatures(): List<BottomFeatureNavigationModel> {
        val bottomFeatures = NavigationFeature.bottomNavigationFeatures
        firstBottomNavigationFeature = bottomFeatures.firstOrNull()?.also {
            bottomNavigationFeaturesOrder.add(it)
        }
        return bottomFeatures.map {
            BottomFeatureNavigationModel(it, it == firstBottomNavigationFeature)
        }
    }

    private fun sendNavigateToFeatureAnalytic(navigationFeature: NavigationFeature) {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(RootEventAnalytic.NavigateToFeature(navigationFeature.name))
            }
        }
    }
}
