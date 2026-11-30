package com.ct200h.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ct200h.launcher.ui.RailItem
import com.ct200h.launcher.ui.Screen
import com.ct200h.launcher.ui.Shell
import com.ct200h.launcher.ui.theme.Label
import com.ct200h.launcher.ui.theme.LocalU
import com.ct200h.launcher.ui.theme.Palette

class MainActivity : ComponentActivity() {

    private var screen by mutableStateOf(Screen.HOME)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        setContent {
            BackHandler { screen = Screen.HOME }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalU provides maxWidth / 100) {
                    Shell(current = screen, onRail = ::onRail) {
                        Crossfade(targetState = screen, animationSpec = tween(150), label = "screen") { s ->
                            when (s) {
                                Screen.HOME -> Label("Home", 2f, Palette.TextSecondary)
                                Screen.APPS -> Label("Apps", 2f, Palette.TextSecondary)
                                Screen.SETTINGS -> Label("Settings", 2f, Palette.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun onRail(item: RailItem) {
        when (item) {
            RailItem.HOME -> screen = Screen.HOME
            RailItem.APPS -> screen = Screen.APPS
            RailItem.SETTINGS -> screen = Screen.SETTINGS
            else -> Unit
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) screen = Screen.HOME
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
