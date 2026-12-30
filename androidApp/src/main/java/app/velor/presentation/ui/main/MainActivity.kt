package app.velor.presentation.ui.main

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.velor.core.ui.extension.uiStateValue
import app.velor.presentation.extension.systemBarStyles
import app.velor.shared.App
import app.velor.shared.handleAlertIntent
import app.velor.shared.presentation.ui.main.viewmodel.MainUiState
import app.velor.shared.presentation.ui.main.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setSplashScreen()
        uiStateObserver()
        if (savedInstanceState == null) handleAlertIntent(intent)
        setContent { App() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAlertIntent(intent)
    }

    private fun uiStateObserver() = lifecycleScope.launch {
        viewModel.uiState.flowWithLifecycle(lifecycle).collect { uiState ->
            setEdgeToEdge(uiState)
        }
    }

    private fun setEdgeToEdge(uiState: MainUiState) {
        val (statusBarStyle, navigationBarStyle) = uiState.appTheme.systemBarStyles
        enableEdgeToEdge(statusBarStyle, navigationBarStyle)
        window.isNavigationBarContrastEnforced = false
    }

    private fun setSplashScreen() {
        installSplashScreen().setKeepOnScreenCondition {
            viewModel.uiStateValue.showSplashScreen
        }
    }
}
