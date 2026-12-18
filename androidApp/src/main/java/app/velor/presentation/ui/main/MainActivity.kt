package app.velor.presentation.ui.main

import android.os.Build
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
        setContent { App() }
    }

    private fun uiStateObserver() = lifecycleScope.launch {
        viewModel.uiState.flowWithLifecycle(lifecycle).collect { uiState ->
            setEdgeToEdge(uiState)
        }
    }

    private fun setEdgeToEdge(uiState: MainUiState) {
        val (statusBarStyle, navigationBarStyle) = uiState.appTheme.systemBarStyles
        enableEdgeToEdge(statusBarStyle, navigationBarStyle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
    }

    private fun setSplashScreen() {
        installSplashScreen().setKeepOnScreenCondition {
            viewModel.uiStateValue.showSplashScreen
        }
    }
}
