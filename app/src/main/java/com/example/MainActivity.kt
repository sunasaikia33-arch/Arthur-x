package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.data.prefs.PerformanceProfile
import com.example.ui.ArthurApp
import com.example.ui.ArthurViewModel
import com.example.ui.theme.ArthurTheme

/**
 * Main entry point extending FragmentActivity so AndroidX BiometricPrompt
 * can unlock Arthur's hardware-backed Password Vault cleanly.
 */
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Enable full edge-to-edge dark obsidian chrome
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val viewModel: ArthurViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val batterySaver = settings.profile == PerformanceProfile.BATTERY_SAVER

            ArthurTheme(batterySaver = batterySaver) {
                ArthurApp(viewModel = viewModel)
            }
        }
    }
}
