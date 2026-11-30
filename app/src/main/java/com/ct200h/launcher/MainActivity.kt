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
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ct200h.launcher.apps.AppsRepository
import com.ct200h.launcher.apps.visibleApps
import com.ct200h.launcher.ui.apps.AppsScreen
import com.ct200h.launcher.data.Prefs
import com.ct200h.launcher.data.Settings
import com.ct200h.launcher.launch.AppLauncher
import com.ct200h.launcher.launch.Slot
import com.ct200h.launcher.launch.Target
import com.ct200h.launcher.launch.resolveMusic
import com.ct200h.launcher.launch.resolveSlot
import kotlinx.coroutines.launch
import com.ct200h.launcher.ui.RailItem
import com.ct200h.launcher.ui.Screen
import com.ct200h.launcher.ui.Shell
import com.ct200h.launcher.ui.theme.Label
import com.ct200h.launcher.ui.theme.LocalU
import com.ct200h.launcher.ui.theme.Palette

class MainActivity : ComponentActivity() {

    private var screen by mutableStateOf(Screen.HOME)
    private var pendingPick by mutableStateOf<Slot?>(null)
    private var settings by mutableStateOf(Settings())

    private val prefs by lazy { Prefs(applicationContext) }
    private val appLauncher by lazy { AppLauncher(applicationContext) }
    private val appsRepo by lazy { AppsRepository(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        lifecycleScope.launch { prefs.settings.collect { settings = it } }
        setContent {
            val allApps by appsRepo.apps.collectAsStateWithLifecycle()
            BackHandler { screen = Screen.HOME }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalU provides maxWidth / 100) {
                    Shell(current = screen, onRail = ::onRail) {
                        Crossfade(targetState = screen, animationSpec = tween(150), label = "screen") { s ->
                            when (s) {
                                Screen.HOME -> Label("Home", 2f, Palette.TextSecondary)
                                Screen.APPS -> AppsScreen(
                                    apps = visibleApps(allApps, settings.hidden, packageName),
                                    iconFor = appsRepo::icon,
                                    onOpen = { appLauncher.open(it) },
                                    onHide = { pkg -> lifecycleScope.launch { prefs.setHidden(pkg, true) } },
                                )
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
            RailItem.MUSIC -> go(resolveMusic(playingPackage(), settings.slots[Slot.MUSIC], appLauncher.installedPackages()))
            RailItem.PHONE -> openSlot(Slot.PHONE)
            RailItem.CAMERA -> openSlot(Slot.CAMERA)
        }
    }

    private fun playingPackage(): String? = null

    private fun openSlot(slot: Slot) =
        go(resolveSlot(slot, settings.slots[slot], appLauncher.installedPackages()))

    /** Opens the target app, or asks the owner to choose one when there is nothing to open. */
    private fun go(target: Target) {
        when (target) {
            is Target.App -> if (!appLauncher.open(target.pkg)) pendingPick = slotOf(target.pkg)
            is Target.Pick -> pendingPick = target.slot
        }
    }

    private fun slotOf(pkg: String): Slot =
        settings.slots.entries.firstOrNull { it.value == pkg }?.key ?: Slot.MUSIC

    override fun onStart() {
        super.onStart()
        appsRepo.start()
    }

    override fun onStop() {
        super.onStop()
        appsRepo.stop()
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
