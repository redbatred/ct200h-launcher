package com.ct200h.launcher

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.imePadding
import com.ct200h.launcher.status.freshTemp
import com.ct200h.launcher.ui.theme.Palette
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.remember
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import com.ct200h.launcher.ui.Intro
import com.ct200h.launcher.ui.home.plainClick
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.ct200h.launcher.apps.AppsRepository
import com.ct200h.launcher.apps.visibleApps
import com.ct200h.launcher.car.CarRepository
import com.ct200h.launcher.car.ObdLink
import com.ct200h.launcher.ui.car.CarScreen
import kotlinx.coroutines.flow.map
import com.ct200h.launcher.data.Place
import com.ct200h.launcher.data.Prefs
import com.ct200h.launcher.data.Settings
import com.ct200h.launcher.launch.AppLauncher
import com.ct200h.launcher.launch.GOOGLE_MAPS
import com.ct200h.launcher.launch.Slot
import com.ct200h.launcher.launch.Target
import com.ct200h.launcher.launch.resolveMusic
import com.ct200h.launcher.launch.resolveSlot
import com.ct200h.launcher.media.NowPlayingRepository
import com.ct200h.launcher.status.Connectivity
import com.ct200h.launcher.status.LocationRepository
import com.ct200h.launcher.status.WeatherRepository
import com.ct200h.launcher.status.formatDate
import com.ct200h.launcher.status.formatTemp
import com.ct200h.launcher.status.formatTime
import com.ct200h.launcher.ui.RailItem
import com.ct200h.launcher.ui.Screen
import com.ct200h.launcher.ui.Shell
import com.ct200h.launcher.ui.apps.AppsScreen
import com.ct200h.launcher.ui.home.HomeScreen
import com.ct200h.launcher.ui.settings.AppPicker
import com.ct200h.launcher.ui.setup.SetupActions
import com.ct200h.launcher.ui.setup.SetupFlow
import com.ct200h.launcher.ui.settings.SettingsActions
import com.ct200h.launcher.ui.settings.SettingsScreen
import com.ct200h.launcher.ui.settings.pickerTitle
import com.ct200h.launcher.ui.theme.LocalU
import java.time.LocalDateTime
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var screen by mutableStateOf(Screen.HOME)
    private var pendingPick by mutableStateOf<Slot?>(null)
    private var focusAddress by mutableStateOf<Boolean?>(null)
    private var settings by mutableStateOf(Settings())
    private var resumes by mutableStateOf(0)
    private var settingsLoaded by mutableStateOf(false)
    private var mapExpanded by mutableStateOf(false)
    private var introDone by mutableStateOf(introPlayed)
    private var clock by mutableStateOf(LocalDateTime.now())
    private var clockMs by mutableStateOf(System.currentTimeMillis())
    private var openAfterPick = true

    private val prefs by lazy { Prefs(applicationContext) }
    private val appLauncher by lazy { AppLauncher(applicationContext) }
    private val appsRepo by lazy { AppsRepository(applicationContext) }
    private val location by lazy { LocationRepository(applicationContext) }
    private val weather by lazy { WeatherRepository(location.fix, lifecycleScope) }
    private val nowPlaying by lazy { NowPlayingRepository(applicationContext) }
    private val connectivity by lazy { Connectivity(applicationContext) }
    private val obd by lazy { ObdLink(applicationContext) }
    private val car by lazy {
        CarRepository(
            link = obd,
            plugAddress = prefs.settings.map { it.plugAddress },
            gpsSpeedKmh = { location.fix.value?.speedKmh },
            scope = lifecycleScope,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        lifecycleScope.launch { prefs.settings.collect { settings = it; settingsLoaded = true } }
        setContent {
            val allApps by appsRepo.apps.collectAsStateWithLifecycle()
            val fix by location.fix.collectAsStateWithLifecycle()
            val reading by weather.reading.collectAsStateWithLifecycle()
            val now by nowPlaying.state.collectAsStateWithLifecycle()
            val art by nowPlaying.artwork.collectAsStateWithLifecycle()
            val online by connectivity.online.collectAsStateWithLifecycle()
            val carState by car.state.collectAsStateWithLifecycle()
            BackHandler { if (screen == Screen.HOME) mapExpanded = false else screen = Screen.HOME }
            BoxWithConstraints(Modifier.fillMaxSize().background(Palette.Background).imePadding()) {
                CompositionLocalProvider(LocalU provides maxWidth / 100) {
                    if (settingsLoaded && !settings.setupDone) {
                        SetupFlow(
                            resumes = resumes,
                            apps = allApps.filter { it.pkg != packageName }.sortedBy { it.label.lowercase() },
                            iconFor = appsRepo::icon,
                            actions = setupActions,
                            onFinished = { lifecycleScope.launch { prefs.setSetupDone() } },
                        )
                    } else if (settingsLoaded) Box(Modifier.fillMaxSize()) { Shell(current = screen, onRail = ::onRail) {
                        // Home stays alive underneath so its map is never rebuilt.
                        HomeScreen(
                                    date = formatDate(clock.toLocalDate()),
                                    temp = formatTemp(freshTemp(reading?.celsius, reading?.atMs ?: 0L, clockMs)),
                                    time = formatTime(clock.toLocalTime()),
                                    fix = fix,
                                    online = online,
                                    now = now,
                                    art = art,
                                    musicLabel = settings.slots[Slot.MUSIC]?.let(appsRepo::label) ?: "Music",
                                    home = settings.home,
                                    work = settings.work,
                                    mapExpanded = mapExpanded,
                                    onExpandMap = { mapExpanded = true },
                                    onCollapseMap = { mapExpanded = false },
                                    onOpenNav = { openSlot(Slot.NAV) },
                                    onOpenMusic = ::openMusic,
                                    onPlayPause = nowPlaying::playPause,
                                    onNext = nowPlaying::next,
                                    onPrev = nowPlaying::previous,
                                    onGo = ::navigate,
                                )
                        AnimatedVisibility(
                            visible = screen != Screen.HOME,
                            enter = fadeIn(tween(150)), exit = fadeOut(tween(150)),
                        ) {
                            val shown = remember { mutableStateOf(screen) }
                            if (screen != Screen.HOME) shown.value = screen
                            Box(Modifier.fillMaxSize().background(Palette.Background).plainClick("Screen") { }) {
                                if (shown.value == Screen.CAR) CarScreen(
                                    date = formatDate(clock.toLocalDate()),
                                    temp = formatTemp(freshTemp(reading?.celsius, reading?.atMs ?: 0L, clockMs)),
                                    time = formatTime(clock.toLocalTime()),
                                    state = carState,
                                    onResetTrip = car::resetTrip,
                                )
                                else if (shown.value == Screen.APPS) AppsScreen(
                                    apps = visibleApps(allApps, settings.hidden, packageName),
                                    iconFor = appsRepo::icon,
                                    onOpen = { appLauncher.open(it) },
                                    onHide = { pkg -> lifecycleScope.launch { prefs.setHidden(pkg, true) } },
                                )
                                else SettingsScreen(
                                    settings = settings,
                                    labelFor = appsRepo::label,
                                    mediaAccess = remember(resumes) { nowPlaying.hasAccess() },
                                    locationAllowed = remember(resumes) { location.hasPermission() },
                                    resumes = resumes,
                                    version = BuildConfig.VERSION_NAME,
                                    focusAddress = focusAddress,
                                    actions = settingsActions,
                                )
                            }
                        }
                        pendingPick?.let { slot ->
                            AppPicker(
                                title = pickerTitle(slot),
                                apps = allApps.filter { it.pkg != packageName }.sortedBy { it.label.lowercase() },
                                iconFor = appsRepo::icon,
                                onPick = { pkg -> assign(slot, pkg) },
                                onDismiss = { pendingPick = null; openAfterPick = true },
                            )
                        }
                    }
                    if (!introDone) Intro(onDone = { introDone = true; introPlayed = true })
                    // build the 3D car once the home screen has settled, so the Car screen opens at once
                    androidx.compose.runtime.LaunchedEffect(introDone) {
                        if (introDone) { kotlinx.coroutines.delay(900); com.ct200h.launcher.ui.car.CarStage.prepare(applicationContext) }
                    }
                    }
                }
            }
        }
    }

    private val settingsActions by lazy {
        SettingsActions(
            pickSlot = { pendingPick = it; openAfterPick = false },
            savePlace = { isHome, address -> lifecycleScope.launch { prefs.setPlace(isHome, address) } },
            unhide = { pkg -> lifecycleScope.launch { prefs.setHidden(pkg, false) } },
            openMediaAccess = { appLauncher.openSystem(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) },
            requestLocation = ::requestLocation,
            openHomeSettings = { appLauncher.openSystem(android.provider.Settings.ACTION_HOME_SETTINGS) },
            openAndroidSettings = { appLauncher.openSystem(android.provider.Settings.ACTION_SETTINGS) },
            pairedPlugs = obd::pairedPlugs,
            bluetoothAllowed = obd::hasPermission,
            requestBluetooth = { bluetoothRequest.launch(Manifest.permission.BLUETOOTH_CONNECT) },
            choosePlug = { plug -> lifecycleScope.launch { prefs.setPlug(plug.address, plug.name) } },
            openBluetoothSettings = { appLauncher.openSystem(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS) },
        )
    }

    private val setupActions by lazy {
        SetupActions(
            openHomeSettings = settingsActions.openHomeSettings,
            requestLocation = ::requestLocation,
            openMediaAccess = settingsActions.openMediaAccess,
            assign = { slot, pkg -> lifecycleScope.launch { prefs.setSlot(slot, pkg) } },
            savePlace = settingsActions.savePlace,
        )
    }

    private val bluetoothRequest =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { resumes++ }

    private val locationRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            location.start()
            resumes++
        }

    private fun requestLocation() = locationRequest.launch(
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    )

    /** Saves the chosen app for a slot. Opens it too when the choice came from pressing a button. */
    private fun assign(slot: Slot, pkg: String) {
        pendingPick = null
        lifecycleScope.launch { prefs.setSlot(slot, pkg) }
        if (openAfterPick) appLauncher.open(pkg)
        openAfterPick = true
    }

    private fun onRail(item: RailItem) {
        pendingPick = null
        when (item) {
            RailItem.HOME -> { if (screen == Screen.HOME) mapExpanded = false; screen = Screen.HOME }
            RailItem.CAR -> screen = Screen.CAR
            RailItem.APPS -> screen = Screen.APPS
            RailItem.SETTINGS -> { focusAddress = null; screen = Screen.SETTINGS }
            RailItem.MUSIC -> openMusic()
            RailItem.PHONE -> openSlot(Slot.PHONE)
            RailItem.CAMERA -> openSlot(Slot.CAMERA)
        }
    }

    /** Launchable packages from memory; asks the system only before the list has loaded. */
    private fun installed(): Set<String> =
        appsRepo.apps.value.mapTo(mutableSetOf()) { it.pkg }.ifEmpty { appLauncher.installedPackages() }

    private fun openMusic() = go(
        resolveMusic(nowPlaying.state.value?.pkg, settings.slots[Slot.MUSIC], installed()),
        Slot.MUSIC,
    )

    private fun openSlot(slot: Slot) =
        go(resolveSlot(slot, settings.slots[slot], installed()), slot)

    /** Opens the target app, or asks the owner to choose one when there is nothing to open. */
    private fun go(target: Target, slot: Slot) {
        when (target) {
            is Target.App -> if (!appLauncher.open(target.pkg)) pendingPick = slot
            is Target.Pick -> pendingPick = target.slot
        }
    }

    /** One tap navigation to a saved place. With no address yet, goes to where it is entered. */
    private fun navigate(place: Place) {
        if (place.address.isBlank()) {
            focusAddress = place.label == settings.home.label
            screen = Screen.SETTINGS
            return
        }
        val nav = settings.slots[Slot.NAV] ?: GOOGLE_MAPS
        if (!appLauncher.navigateTo(place.address, nav)) pendingPick = Slot.NAV
    }

    private val clockReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) = tickClock()
    }

    private fun tickClock() {
        clock = LocalDateTime.now()
        clockMs = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        registerReceiver(clockReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
        tickClock()
        appsRepo.start()
        location.start()
        connectivity.start()
    }

    override fun onResume() {
        super.onResume()
        location.start()
        nowPlaying.refresh()
        tickClock()
        resumes++
    }

    override fun onStop() {
        super.onStop()
        try { unregisterReceiver(clockReceiver) } catch (e: IllegalArgumentException) { }
        nowPlaying.pause()
        appsRepo.stop()
        location.stop()
        connectivity.stop()
    }

    override fun onDestroy() {
        super.onDestroy()
        nowPlaying.stop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            if (screen == Screen.HOME) mapExpanded = false
            screen = Screen.HOME
            pendingPick = null
            openAfterPick = true
        }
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

    private companion object {
        /** The intro plays once each time the unit starts, not each time Home is pressed. */
        var introPlayed = false
    }
}
