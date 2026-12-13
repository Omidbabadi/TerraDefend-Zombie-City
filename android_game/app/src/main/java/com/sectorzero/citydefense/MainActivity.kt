package com.sectorzero.citydefense

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModelProvider
import com.sectorzero.citydefense.presentation.ui.AndroidGameScreen
import com.sectorzero.citydefense.presentation.viewmodel.AndroidGameViewModel
import com.sectorzero.citydefense.presentation.viewmodel.AndroidGameViewModelFactory

class MainActivity : ComponentActivity() {

    private lateinit var gameViewModel: AndroidGameViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Fullscreen landscape game mode: keep screen awake, extend into display cutouts, hide system bars
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()

        val appContainer = (application as SectorZeroApp).container
        gameViewModel = ViewModelProvider(
            this,
            AndroidGameViewModelFactory(appContainer)
        )[AndroidGameViewModel::class.java]

        setContent {
            AndroidGameScreen(viewModel = gameViewModel)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    override fun onStop() {
        super.onStop()
        if (::gameViewModel.isInitialized) {
            gameViewModel.saveCurrentCampaign(showBanner = false)
        }
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
