package com.dexdeck.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.dexdeck.app.data.AppMode
import com.dexdeck.app.ui.screens.ClientDashboardScreen
import com.dexdeck.app.ui.screens.HostScreen
import com.dexdeck.app.ui.screens.ModeSelectScreen
import com.dexdeck.app.ui.theme.Bg
import com.dexdeck.app.ui.theme.DeXDeckTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            DeXDeckTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                    val mode by viewModel.mode.collectAsState()
                    when (mode) {
                        AppMode.UNSET -> ModeSelectScreen(viewModel)
                        AppMode.HOST -> HostScreen(viewModel)
                        AppMode.CLIENT -> ClientDashboardScreen(viewModel)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
        viewModel.refreshLocalIp()
    }
}
