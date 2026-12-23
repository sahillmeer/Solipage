package org.solipage.app

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import org.solipage.app.domain.AnimationPreference
import org.solipage.app.domain.ThemeMode
import org.solipage.app.ui.SolipageViewModel
import org.solipage.app.ui.components.rememberSystemReducedMotion
import org.solipage.app.ui.navigation.SolipageRoot
import org.solipage.app.ui.theme.SolipageTheme

class MainActivity : FragmentActivity() {
    private val viewModel: SolipageViewModel by viewModels()

    /** Registered strictly while the reader is active with volume-key navigation enabled. */
    var volumeKeyPageHandler: ((forward: Boolean) -> Boolean)? = null

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handler = volumeKeyPageHandler
        if (handler != null && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_DOWN -> if (handler(true)) return true
                KeyEvent.KEYCODE_VOLUME_UP -> if (handler(false)) return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val prefs by viewModel.preferences.collectAsState()
            val systemReducedMotion = rememberSystemReducedMotion()
            val effectiveReducedMotion = systemReducedMotion ||
                prefs.animationPreference == AnimationPreference.OFF ||
                prefs.forceReducedMotion
            val darkTheme = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK, ThemeMode.AMOLED -> true
            }

            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }

            SolipageTheme(
                themeMode = prefs.themeMode,
                accentColor = prefs.accentColor,
                interfaceFont = prefs.interfaceFont,
                animationPreference = prefs.animationPreference,
                hapticsEnabled = prefs.hapticsEnabled,
                interfaceDensity = prefs.interfaceDensity,
                reducedMotion = effectiveReducedMotion
            ) {
                SolipageRoot(
                    viewModel = viewModel,
                    systemReducedMotion = systemReducedMotion
                )
            }
        }
    }
}
