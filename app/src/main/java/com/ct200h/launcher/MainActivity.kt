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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.ct200h.launcher.launch.raised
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
            onTripEnded = { trip -> lifecycleScope.launch { prefs.addTrip(trip, System.currentTimeMillis()) } },
        )
    }
    private val speedLimit by lazy { com.ct200h.launcher.status.SpeedLimitRepository(lifecycleScope) }
    private val driveTimes by lazy {
        com.ct200h.launcher.status.DriveTimes(lifecycleScope) { isHome, address, found -> lifecycleScope.launch { prefs.setPlaceAt(isHome, address, found.lat, found.lon, found.label) } }
    }
    private val audio by lazy { getSystemService(android.media.AudioManager::class.java) }
    private var volume by mutableStateOf(0f)
    private var muted by mutableStateOf(false)
    private var panelOpen by mutableStateOf(false)
    private var offlineFor by mutableStateOf<Long?>(null)
    /** The screen is resting: black with the time, until it is touched. */
    private var screenOff by mutableStateOf(false)
    /** The brightness day and night ask for; -1 leaves it to the unit. */
    private var autoLevel = -1f
    private var focused by mutableStateOf(true)
    /** The rail button just tapped that opens something outside this screen; lit until that has opened. */
    private var railLit by mutableStateOf<RailItem?>(null)
    private var recentApps by mutableStateOf(listOf<String>())
    /** The navigation app is shown inside this screen's frame; everything else opens full screen. */
    private fun frameFor(pkg: String): com.ct200h.launcher.launch.Frame? =
        if (pkg == settings.slots[Slot.NAV]) com.ct200h.launcher.launch.navFrame(window.decorView.width, window.decorView.height) else null

    /** The navigation app currently shown in a window inside this screen, if any. */
    private var windowedNav by mutableStateOf<String?>(null)

    /** Touching the rail brings this screen forward, which already covers the window; just note that it is away. */
    private fun hideNav() = Unit

    /** The bottom bar and the cards need nothing extra: [syncNav] brings the map back after any touch here. */
    private fun keepNav(action: () -> Unit): () -> Unit = action

    /** Whether the navigation window is believed to be in front of this screen right now. */
    private var navFront = false

    /**
     * Where the unit can show apps in a window, Google Maps is the home screen's map. Its window sits
     * above this screen while the home screen shows with nothing over it. Touches around it reach this
     * screen through [ShellService] without moving any window, so nothing here acts on a touch; this
     * only acts when the answer to "should the map be showing" changes, or when this screen has been
     * brought forward some other way.
     */
    private fun syncNav() {
        if (!appLauncher.windowsAllowed()) return
        val nav = settings.slots[Slot.NAV] ?: GOOGLE_MAPS
        val want = wantsMap()
        // corners and touch panes are on for exactly as long as the map belongs on screen
        ShellService.framed = nav
        ShellService.adorn(want)
        if (want) refreshStrip()
        if (want && !navFront) {
            if (!awaitingMap) ShellService.cover(null)
            if (appLauncher.open(nav, frameFor(nav))) { windowedNav = nav; navFront = true; mapExpanded = false }
        } else if (!want && navFront) {
            navFront = false
            leaveMap()
        }
    }

    /** Whether this screen, not the map's window, is the one in front right now. */
    private var inFront = true
    private var mapTries = 0

    /**
     * Looks after the framed map for as long as Home is showing. If the map should be there but this
     * screen is the one in front (Android closed the map, or it crashed), it is opened again.
     */
    private suspend fun watchMap() {
        var tryAt = 0L
        while (true) {
            kotlinx.coroutines.delay(1000)
            // the map is in front: all is well, and the next trouble starts with quick tries again
            // where the map's window sits is looked at every few seconds, which is often enough and costs the map nothing
            if (!inFront && !focused && ++looks % 3 == 0) straighten()
            // Android does not always say when this screen is in front again (it stays silent when the map is
            // closed underneath), but it does hand this screen the focus, which the map otherwise holds
            if (!inFront && !focused) { mapTries = 0; tryAt = 0L; continue }
            if (!appLauncher.windowsAllowed() || !wantsMap() || switching || held || awaitingMap) { tryAt = 0L; continue }
            val now = android.os.SystemClock.uptimeMillis()
            if (tryAt == 0L) tryAt = now + com.ct200h.launcher.launch.mapRetryMs(mapTries)
            else if (now >= tryAt) { mapTries++; navFront = false; syncNav(); tryAt = now + com.ct200h.launcher.launch.mapRetryMs(mapTries) }
        }
    }

    private var askew = 0
    private var looks = 0
    private var straightenedAt = 0L

    /**
     * Checks that the map's window is exactly in its frame, and if it has been moved or resized, puts it
     * back. Android gives no way to move another app's window, so the map is closed and opened afresh,
     * which only the unit's owner may do; it takes a second or two and is needed rarely, if ever.
     */
    private suspend fun straighten() {
        if (!wantsMap() || switching || held || awaitingMap) { askew = 0; return }
        val actual = ShellService.instance?.framedBounds() ?: return
        val w = window.decorView.width; val h = window.decorView.height
        val bar = com.ct200h.launcher.launch.buttonBar(android.os.Build.VERSION.SDK_INT, resources.displayMetrics.density)
        val wanted = com.ct200h.launcher.launch.navFrame(w, h).raised(bar)
        if (!com.ct200h.launcher.launch.displaced(wanted, actual)) { askew = 0; return }
        // seen twice running, so a window caught mid-change is not mistaken for one out of place
        if (++askew < 2) { looks = 2; return }
        askew = 0
        val now = android.os.SystemClock.uptimeMillis()
        if (!isOwner || now - straightenedAt < 20_000) return
        straightenedAt = now
        val nav = settings.slots[Slot.NAV] ?: GOOGLE_MAPS
        val dpm = getSystemService(android.app.admin.DevicePolicyManager::class.java) ?: return
        val admin = android.content.ComponentName(this, AdminReceiver::class.java)
        android.util.Log.i("Switch", "map window out of place at $actual, wanted $wanted: opening it afresh")
        runCatching {
            dpm.setApplicationHidden(admin, nav, true)
            kotlinx.coroutines.delay(400)
            dpm.setApplicationHidden(admin, nav, false)
        }
        kotlinx.coroutines.delay(600)
        navFront = false
        syncNav()
    }

    private val fixedAt = mutableMapOf<String, Long>()

    /**
     * Called when an app other than the map has turned up in a small floating window. Android keeps a
     * memory of that and opens the app the same way every time; the only way to clear it is to close
     * the app completely, which the unit's owner may do. It is then opened again, full screen.
     */
    fun fixWindowed(pkg: String) {
        val now = android.os.SystemClock.uptimeMillis()
        // Android's own settings are never closed like this, whatever shape their windows take
        if (!isOwner || pkg == packageName || pkg == "com.android.settings" || now - (fixedAt[pkg] ?: 0L) < 30_000) return
        fixedAt[pkg] = now
        val dpm = getSystemService(android.app.admin.DevicePolicyManager::class.java) ?: return
        val admin = android.content.ComponentName(this, AdminReceiver::class.java)
        android.util.Log.i("Switch", "$pkg opened in a floating window: opening it afresh, full screen")
        lifecycleScope.launch {
            runCatching {
                dpm.setApplicationHidden(admin, pkg, true)
                kotlinx.coroutines.delay(400)
                dpm.setApplicationHidden(admin, pkg, false)
            }
            kotlinx.coroutines.delay(700)
            appLauncher.open(pkg)
        }
    }

    /** Whether the framed map belongs on screen right now: Home is showing with nothing over it, and the map app exists. */
    private fun wantsMap(): Boolean = com.ct200h.launcher.launch.mapWanted(
        onHome = screen == Screen.HOME,
        covered = panelOpen || wifiOpen || screenOff || pendingPick != null,
        away = away,
        ready = introDone && settings.setupDone,
        installed = (settings.slots[Slot.NAV] ?: GOOGLE_MAPS) in installed(),
    )

    /**
     * Set the moment another app or one of Android's own screens is opened from here. Until this screen
     * has been left and come back to, the map is not put in front and nothing of this screen (the map's
     * corners, the strip above it, a held picture) is left lying over the app that was asked for.
     */
    private var away = false
    private var wasLeft = false

    private fun goingAway() {
        away = true; wasLeft = false
        navFront = false
        ShellService.adorn(false)
        uncover()
        // if nothing actually opened, this screen is never left: carry on as before
        lifecycleScope.launch { kotlinx.coroutines.delay(3000); if (away && !wasLeft) { away = false; syncNav() } }
    }

    /** Opens one of Android's own screens, standing the map down first. False when this unit does not have it. */
    private fun openSystem(action: String): Boolean {
        goingAway()
        val opened = appLauncher.openSystem(action)
        if (!opened) { away = false; syncNav() }
        return opened
    }

    private fun closePanel() { if (screen == Screen.HOME && !wifiOpen && !screenOff && !away) arriving { panelOpen = false } else panelOpen = false }

    /** Sets the backlight: as low as it goes while the screen rests, else what was set by hand, else day or night. */
    private fun applyBrightness() {
        val level = if (screenOff) 0.01f else handBrightness ?: autoLevel
        if (window.attributes.screenBrightness != level) window.attributes = window.attributes.apply { screenBrightness = level }
    }

    private fun restScreen() { screenOff = true; applyBrightness() }

    private fun wakeScreen() {
        if (!screenOff) return
        val wake = { screenOff = false; applyBrightness() }
        // on Home the black screen is held until the map is back in front, so it returns in one step
        if (screen == Screen.HOME && !panelOpen) arriving(wake) else wake()
    }

    /** Called when [ShellService] has just started: everything it shows for this screen is set up afresh. */
    fun onShellReady() { stripPending = false; syncNav() }

    private var stripPending = false
    private var stripAsked = 0L
    private var stripAgain = false
    private val stripPictures = arrayOfNulls<android.graphics.Bitmap>(2)
    private var stripTurn = 0

    /**
     * Sends [ShellService] a fresh picture of this screen's strip just above the map's frame, which the
     * map's window reaches into. Called after every frame this screen draws while the map is showing, so
     * the strip always matches the date line it covers part of.
     */
    private fun refreshStrip() {
        if (!ShellService.adornWanted || ShellService.instance == null) return
        // a frame drawn while a picture is being taken means that picture may already be old: take another after it
        // a picture that never came back must not hold up every later one
        if (stripPending && android.os.SystemClock.uptimeMillis() - stripAsked < 1000) { stripAgain = true; return }
        val w = window.decorView.width; val h = window.decorView.height
        val frame = com.ct200h.launcher.launch.navFrame(w, h)
        val bar = com.ct200h.launcher.launch.buttonBar(android.os.Build.VERSION.SDK_INT, resources.displayMetrics.density).coerceAtMost(frame.top)
        if (bar <= 0 || w == 0) return
        stripPending = true; stripAsked = android.os.SystemClock.uptimeMillis()
        afterFrames(1) {
            // two pictures take turns, so the one on screen is never the one being written
            stripTurn = 1 - stripTurn
            val into = stripPictures[stripTurn]?.takeIf { it.width == frame.right - frame.left && it.height == bar }
                ?: android.graphics.Bitmap.createBitmap(frame.right - frame.left, bar, android.graphics.Bitmap.Config.ARGB_8888).also { stripPictures[stripTurn] = it }
            runCatching {
                android.view.PixelCopy.request(window, android.graphics.Rect(frame.left, frame.top - bar, frame.right, frame.top), into, { result ->
                    stripPending = false
                    if (result == android.view.PixelCopy.SUCCESS) ShellService.strip(into)
                    if (stripAgain) { stripAgain = false; refreshStrip() }
                }, android.os.Handler(mainLooper))
            }.onFailure { stripPending = false }
        }
    }

    private fun afterFrames(count: Int, then: () -> Unit) {
        if (count <= 0) { then(); return }
        android.view.Choreographer.getInstance().postFrameCallback { afterFrames(count - 1, then) }
    }

    /**
     * Runs [then] once what [view] shows now has actually reached the glass, instead of guessing a number
     * of frames. On units too old to say, and if no frame comes, it falls back to waiting a few frames.
     */
    private fun whenShown(view: android.view.View, extra: Int = 0, then: () -> Unit) {
        var done = false
        val once = { if (!done) { done = true; afterFrames(extra, then) } }
        if (android.os.Build.VERSION.SDK_INT >= 29 && view.isAttachedToWindow) {
            view.viewTreeObserver.registerFrameCommitCallback { view.post(once) }
            view.invalidate()
            afterFrames(8, once)
        } else afterFrames(3, once)
    }

    /** A picture of this whole screen as it is drawn now; with [hole], the map's frame is left clear. Null if it cannot be taken. */
    private fun snapshot(hole: Boolean, then: (android.graphics.Bitmap?) -> Unit) {
        val w = window.decorView.width; val h = window.decorView.height
        val t0 = android.os.SystemClock.uptimeMillis()
        val picture = runCatching { android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888) }.getOrNull()
        if (picture == null || w == 0) { then(null); return }
        runCatching {
            android.view.PixelCopy.request(window, picture, { result ->
                android.util.Log.i("Switch", "picture hole=$hole copied in ${android.os.SystemClock.uptimeMillis() - t0} ms")
                if (result != android.view.PixelCopy.SUCCESS) then(null) else {
                    if (hole) {
                        val f = com.ct200h.launcher.launch.navFrame(w, h)
                        // the opening has the same rounded corners the map wears, so the map never looks square
                        val box = android.graphics.RectF(f.left.toFloat(), f.top.toFloat(), f.right.toFloat(), f.bottom.toFloat())
                        val round = w / 100f * 2f
                        val canvas = android.graphics.Canvas(picture)
                        canvas.drawRect(box, android.graphics.Paint().apply { color = android.graphics.Color.BLACK })
                        canvas.drawRoundRect(box, round, round, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
                        })
                    }
                    if (hole) then(picture) else solid(picture) { android.util.Log.i("Switch", "picture ready in ${android.os.SystemClock.uptimeMillis() - t0} ms"); then(it) }
                }
            }, android.os.Handler(mainLooper))
        }.onFailure { then(null) }
    }

    /**
     * A picture of the window leaves a clear hole where the 3D car is drawn, because the car has its own
     * surface. This fills the picture in: black underneath, the car itself where it is, the window on top.
     */
    private fun solid(window: android.graphics.Bitmap, then: (android.graphics.Bitmap?) -> Unit) {
        val whole = runCatching { android.graphics.Bitmap.createBitmap(window.width, window.height, android.graphics.Bitmap.Config.ARGB_8888) }.getOrNull()
        if (whole == null) { then(window); return }
        val canvas = android.graphics.Canvas(whole)
        canvas.drawColor(android.graphics.Color.BLACK)
        fun finish() { canvas.drawBitmap(window, 0f, 0f, null); then(whole) }
        val view = com.ct200h.launcher.ui.car.CarStage.peek()?.shownOn
        if (view == null || view.width == 0 || !view.holder.surface.isValid) { finish(); return }
        val car = runCatching { android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888) }.getOrNull()
        if (car == null) { finish(); return }
        runCatching {
            android.view.PixelCopy.request(view, car, { result ->
                if (result == android.view.PixelCopy.SUCCESS) {
                    val at = IntArray(2); view.getLocationInWindow(at)
                    canvas.drawBitmap(car, at[0].toFloat(), at[1].toFloat(), null)
                }
                finish()
            }, android.os.Handler(mainLooper))
        }.onFailure { finish() }
    }

    /**
     * Makes a change that takes the map off screen, so that the eye sees one switch and nothing else.
     * First a picture of this screen as it is now is held over everything (with the map showing through
     * it), so nothing appears to move. Under that, the change is made and drawn. Then the picture is
     * swapped for one of the new screen, in a single step, and this screen is brought forward beneath it.
     */
    private fun leaving(change: () -> Unit) {
        if (switching) { queued = { leaving(change) }; return }
        if (!navFront || ShellService.instance == null) { change(); return }
        switchBegan = android.os.SystemClock.uptimeMillis()
        beginSwitch()
        snapshot(hole = true) { before ->
            if (before == null) { change(); endSwitch(); return@snapshot }
            held = true
            ShellService.cover(before) { change() }
            // never leave the picture up if something goes wrong
            lifecycleScope.launch { kotlinx.coroutines.delay(1500); if (held) { uncover() } }
        }
    }
    private var held = false

    /** Takes the held picture away. The 3D car, kept still behind it, starts its arrival only now, so none of it is missed. */
    private fun uncover() { held = false; ShellService.cover(null); com.ct200h.launcher.ui.car.CarStage.peek()?.go(); endSwitch() }

    /**
     * A switch to or from the map takes a few frames to finish. A second one asked for in that time
     * waits its turn; without this the two could finish in the wrong order and leave the wrong screen up.
     * Only the latest request is kept: it is where the driver wants to end up.
     */
    private var switching = false
    private var switchNo = 0
    private var queued: (() -> Unit)? = null

    private fun beginSwitch() {
        switching = true
        val mine = ++switchNo
        // never left stuck: if this switch has not settled in good time, the next may go
        lifecycleScope.launch { kotlinx.coroutines.delay(2000); if (switching && switchNo == mine) endSwitch() }
    }

    private fun endSwitch() {
        if (!switching) return
        switching = false
        queued?.let { next -> queued = null; window.decorView.post(next) }
    }
    private var switchBegan = 0L

    /** Makes a change that brings the map on screen: the old screen is held as a picture until the map is in front. */
    private fun arriving(change: () -> Unit) {
        if (switching) { queued = { arriving(change) }; return }
        if (!appLauncher.windowsAllowed() || ShellService.instance == null || navFront) { change(); return }
        beginSwitch()
        snapshot(hole = false) { before ->
            if (before != null) { ShellService.cover(before); held = true; awaitingMap = true }
            change()
            if (before == null) endSwitch()
            lifecycleScope.launch { kotlinx.coroutines.delay(1200); if (awaitingMap) { awaitingMap = false; uncover() } }
        }
    }
    private var awaitingMap = false

    /** Called once the change has been made: swaps in the picture of the new screen and brings this screen forward. */
    private fun leaveMap() {
        fun forward() {
            android.util.Log.i("Switch", "new screen shown ${android.os.SystemClock.uptimeMillis() - switchBegan} ms after the touch")
            // "no user action": the map is being covered by this screen, not left by the driver, so a map that is
            // guiding must not shrink itself into a floating picture
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_NO_USER_ACTION))
            overridePendingTransition(0, 0)
            lifecycleScope.launch { kotlinx.coroutines.delay(900); uncover() }
        }
        // the car has its own surface, which takes a moment longer to appear than the rest of the screen
        whenShown(window.decorView, extra = if (screen == Screen.CAR) 3 else 1) {
            snapshot(hole = false) { after ->
                // the new picture must be on the glass before this screen comes forward; otherwise, for one
                // frame, the old picture's map opening shows the new screen through it
                if (after != null && !navFront) ShellService.cover(after) { forward() }
                else forward()
            }
        }
    }

    private fun openApp(pkg: String): Boolean {
        val framed = frameFor(pkg) != null && appLauncher.windowsAllowed()
        if (framed) screen = Screen.HOME else goingAway()
        val opened = appLauncher.open(pkg, frameFor(pkg))
        if (opened && framed) { windowedNav = pkg; ShellService.framed = pkg; mapExpanded = false; navFront = true; ShellService.adorn(true) }
        else if (opened) { navFront = false; ShellService.adorn(false) }
        if (!opened && !framed) { away = false; syncNav() }
        if (opened) recentApps = com.ct200h.launcher.launch.noteOpened(recentApps, pkg)
        return opened
    }
    /** A brightness the driver set by hand in the panel; null follows day and night. */
    private var handBrightness by mutableStateOf<Float?>(null)
    private fun volumeTo(share: Float) {
        val max = audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        runCatching { audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, (share * max).toInt(), 0) }
        readVolume()
    }
    private var wifiOn by mutableStateOf(false)
    private var bluetoothOn by mutableStateOf(false)
    private val wifi by lazy { applicationContext.getSystemService(android.net.wifi.WifiManager::class.java) }
    private val bluetooth by lazy { getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter }
    private fun readRadios() {
        wifiOn = runCatching { wifi.isWifiEnabled }.getOrDefault(false)
        bluetoothOn = runCatching { bluetooth?.isEnabled == true }.getOrDefault(false)
    }
    /** Only the unit's owner may switch these from an app; otherwise the system's own screen opens. */
    @Suppress("DEPRECATION")
    private val wifiNets by lazy { com.ct200h.launcher.status.WifiNetworks(this) }
    private var wifiOpen by mutableStateOf(false)
    private var wifiList by mutableStateOf<List<com.ct200h.launcher.status.Network>>(emptyList())
    private var wifiMessage by mutableStateOf<String?>(null)
    private var joining: Pair<String, Long>? = null

    /** Joins a network from the chooser and says how it went on the chooser's second line. */
    private fun joinWifi(name: String, password: String?) {
        if (wifiNets.join(name, password)) { wifiMessage = "Joining $name"; joining = name to android.os.SystemClock.uptimeMillis() }
        else { wifiMessage = "Could not join $name"; joining = null }
    }

    /** Keeps the chooser's list fresh while it is open, and settles the "Joining" line. */
    private suspend fun watchWifi() {
        var round = 0
        while (wifiOpen) {
            if (round++ % 5 == 0) wifiNets.scan()
            readRadios()
            wifiList = wifiNets.list()
            joining?.let { (name, since) ->
                if (wifiList.any { it.connected && it.name == name }) { wifiMessage = null; joining = null }
                else if (android.os.SystemClock.uptimeMillis() - since > 20_000) { wifiMessage = "Could not join $name. Check the password."; joining = null }
            }
            kotlinx.coroutines.delay(2000)
        }
    }

    private fun toggleWifi() {
        val done = isOwner && runCatching { wifi.setWifiEnabled(!wifiOn) }.getOrDefault(false)
        if (!done) openSystem(android.provider.Settings.ACTION_WIFI_SETTINGS)
        lifecycleScope.launch { repeat(4) { kotlinx.coroutines.delay(800); readRadios() } }
    }
    @Suppress("DEPRECATION", "MissingPermission")
    private fun toggleBluetooth() {
        val done = isOwner && runCatching { if (bluetoothOn) bluetooth!!.disable() else bluetooth!!.enable() }.getOrDefault(false)
        if (!done) openSystem(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)
        lifecycleScope.launch { repeat(4) { kotlinx.coroutines.delay(800); readRadios() } }
    }

    private val isOwner: Boolean
        get() = getSystemService(android.app.admin.DevicePolicyManager::class.java)?.isDeviceOwnerApp(packageName) == true

    /**
     * As the unit's owner, keep Android's own bars away: no pull-down, no taskbar, no gesture strip.
     * Every installed app stays allowed, so Maps, Spotify and the rest open as usual, and the
     * Home key still brings this screen back.
     */
    private fun ownTheBars() {
        val dpm = getSystemService(android.app.admin.DevicePolicyManager::class.java) ?: return
        if (!dpm.isDeviceOwnerApp(packageName)) return
        val admin = android.content.ComponentName(this, AdminReceiver::class.java)
        runCatching {
            dpm.setStatusBarDisabled(admin, true)
            if (android.os.Build.VERSION.SDK_INT >= 31) dpm.setPermissionGrantState(
                admin, packageName, android.Manifest.permission.BLUETOOTH_CONNECT, android.app.admin.DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED,
            )
            dpm.setLockTaskPackages(admin, packageManager.getInstalledApplications(0).map { it.packageName }.toTypedArray())
            // on this screen nothing of Android's may appear; see [lendHome] for other apps
            if (android.os.Build.VERSION.SDK_INT >= 28) dpm.setLockTaskFeatures(admin, android.app.admin.DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
            // on recent Android the stock home app keeps drawing its strip of icons even when it is not
            // the home screen. Hidden, it draws nothing. It is only hidden, never removed: see [releaseTheBars]
            if (android.os.Build.VERSION.SDK_INT >= 32) otherHomeApps().forEach { dpm.setApplicationHidden(admin, it, true) }
            val am = getSystemService(android.app.ActivityManager::class.java)
            if (am.lockTaskModeState == android.app.ActivityManager.LOCK_TASK_MODE_NONE) startLockTask()
        }
    }

    /** Other apps on the unit that can act as the home screen. */
    private fun otherHomeApps(): List<String> =
        packageManager.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.distinct().filter { it != packageName && it != "com.android.settings" }

    /** Home apps this screen has hidden, found again so they can be brought back. */
    private fun hiddenHomeApps(): List<String> {
        val dpm = getSystemService(android.app.admin.DevicePolicyManager::class.java) ?: return emptyList()
        val admin = android.content.ComponentName(this, AdminReceiver::class.java)
        return packageManager.getInstalledApplications(android.content.pm.PackageManager.MATCH_UNINSTALLED_PACKAGES)
            .map { it.packageName }.filter { runCatching { dpm.isApplicationHidden(admin, it) }.getOrDefault(false) }
    }

    /** While another app is in front, Android's Home control is allowed, so there is always a way back here. */
    private fun lendHome() {
        val dpm = getSystemService(android.app.admin.DevicePolicyManager::class.java) ?: return
        if (!dpm.isDeviceOwnerApp(packageName) || android.os.Build.VERSION.SDK_INT < 28) return
        runCatching {
            dpm.setLockTaskFeatures(
                android.content.ComponentName(this, AdminReceiver::class.java),
                android.app.admin.DevicePolicyManager.LOCK_TASK_FEATURE_HOME or android.app.admin.DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS,
            )
        }
    }

    /** Hands the bars back to Android and gives up being the unit's owner. */
    private fun releaseTheBars() {
        val dpm = getSystemService(android.app.admin.DevicePolicyManager::class.java) ?: return
        runCatching { stopLockTask() }
        runCatching {
            val admin = android.content.ComponentName(this, AdminReceiver::class.java)
            hiddenHomeApps().forEach { dpm.setApplicationHidden(admin, it, false) }
            dpm.setStatusBarDisabled(android.content.ComponentName(this, AdminReceiver::class.java), false)
            dpm.clearDeviceOwnerApp(packageName)
        }
    }
    private fun readVolume() {
        val max = audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        volume = audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / max
        muted = runCatching { audio.isStreamMute(android.media.AudioManager.STREAM_MUSIC) }.getOrDefault(false)
        // a silenced stream reports no volume; the bar keeps showing the level it will come back at
        if (muted && lastLevel > 0f) volume = lastLevel else if (!muted) lastLevel = volume
    }
    private var lastLevel = 0f
    private fun toggleMute() {
        runCatching { audio.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_TOGGLE_MUTE, 0) }
        readVolume()
    }
    /** Volume steps added for road speed right now; taken back as the car slows, or when the setting goes off. */
    private var boost = 0
    private fun followSpeed(kmh: Double?) {
        // turning the volume up would end a silence the driver asked for; the step is made up once the sound is back
        if (muted) return
        val next = if (settings.louderAtSpeed) com.ct200h.launcher.status.nextBoost(boost, kmh) else 0
        if (next == boost) return
        val way = if (next > boost) android.media.AudioManager.ADJUST_RAISE else android.media.AudioManager.ADJUST_LOWER
        // relative steps, so a level the driver sets by hand is kept and only the extra comes and goes
        repeat(kotlin.math.abs(next - boost)) { runCatching { audio.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, way, 0) } }
        boost = next
        readVolume()
    }
    private fun nudgeVolume(direction: Int) {
        runCatching { audio.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, direction, 0) }
        readVolume()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = this
        // brought back after the process ended mid-drive: the launch animation belongs to starting the car only
        if (intent.getBooleanExtra(LauncherApp.REVIVED, false)) { introPlayed = true; introDone = true }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        // lay this screen out over the whole display whatever Android's bars are doing, so nothing
        // shifts when another app (Maps in its frame) has the focus and the bars come back
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        if (android.os.Build.VERSION.SDK_INT >= 30) window.decorView.setOnApplyWindowInsetsListener { view, insets ->
            // Android's bars are never given room here: report them as taking none, keep the keyboard's
            val bare = android.view.WindowInsets.Builder(insets)
                .setInsets(android.view.WindowInsets.Type.systemBars(), android.graphics.Insets.NONE)
                .setInsetsIgnoringVisibility(android.view.WindowInsets.Type.systemBars(), android.graphics.Insets.NONE)
                .build()
            view.onApplyWindowInsets(bare)
        }
        hideSystemBars()
        lifecycleScope.launch { prefs.settings.collect { settings = it; settingsLoaded = true } }
        // whatever this screen draws above the map is copied to the strip that hides Android's window buttons
        window.decorView.viewTreeObserver.addOnDrawListener { refreshStrip() }
        setContent {
            val allApps by appsRepo.apps.collectAsStateWithLifecycle()
            val fix by location.fix.collectAsStateWithLifecycle()
            val reading by weather.reading.collectAsStateWithLifecycle()
            val now by nowPlaying.state.collectAsStateWithLifecycle()
            val art by nowPlaying.artwork.collectAsStateWithLifecycle()
            val online by connectivity.online.collectAsStateWithLifecycle()
            val carState by car.state.collectAsStateWithLifecycle()
            val limit by speedLimit.limit.collectAsStateWithLifecycle()
            val notesNow by com.ct200h.launcher.media.MediaListenerService.current.collectAsStateWithLifecycle()
            androidx.compose.runtime.LaunchedEffect(fix, online, settings.speedLimit) { if (settings.speedLimit) speedLimit.update(fix, online) }
            // dim the screen after dusk, by the sun's position where the car is
            androidx.compose.runtime.LaunchedEffect(fix?.let { (it.lat * 10).toInt() to (it.lon * 10).toInt() }, clockMs / 600_000, settings.nightDim) {
                val at = fix ?: return@LaunchedEffect
                autoLevel = com.ct200h.launcher.status.brightnessFor(settings.nightDim && com.ct200h.launcher.status.isNight(System.currentTimeMillis(), at.lat, at.lon))
                applyBrightness()
            }
            androidx.compose.runtime.LaunchedEffect(Unit) { readVolume() }
            // how long the unit has been without internet, counted while it lasts
            androidx.compose.runtime.LaunchedEffect(online) {
                offlineFor = null
                if (!online) { val since = android.os.SystemClock.elapsedRealtime(); while (true) { offlineFor = android.os.SystemClock.elapsedRealtime() - since; kotlinx.coroutines.delay(5000) } }
            }
            androidx.compose.runtime.LaunchedEffect(Unit) { com.ct200h.launcher.ui.TouchSound.prepare(applicationContext) }
            androidx.compose.runtime.LaunchedEffect(settings.touchSound, volume) {
                com.ct200h.launcher.ui.TouchSound.on = settings.touchSound; com.ct200h.launcher.ui.TouchSound.musicShare = volume
            }
            androidx.compose.runtime.LaunchedEffect(Unit) { watchMap() }
            val drives by driveTimes.times.collectAsStateWithLifecycle()
            androidx.compose.runtime.LaunchedEffect(fix, online, settings.driveTimes, settings.home, settings.work, clockMs / 60_000) {
                driveTimes.update(settings.driveTimes, fix, online, settings.home, settings.homeAt, settings.work, settings.workAt)
            }
            val roadSpeed = carState.readings.speedKmh ?: fix?.speedKmh
            androidx.compose.runtime.LaunchedEffect(roadSpeed?.let { (it / 5).toInt() }, settings.louderAtSpeed) { followSpeed(roadSpeed) }
            // after any change of screen, or any touch that brought this screen forward, settle the map
            androidx.compose.runtime.LaunchedEffect(screen, panelOpen, wifiOpen, screenOff, pendingPick, introDone, settingsLoaded, resumes) {
                syncNav()
            }
            // get the icons ready as soon as the list of apps is known
            androidx.compose.runtime.LaunchedEffect(allApps.size) { com.ct200h.launcher.ui.warmIcons(allApps.map { it.pkg }, appsRepo::icon) }
            // Back takes the same smooth path as the buttons do, so the map arrives in one step
            BackHandler { if (screenOff) wakeScreen() else if (panelOpen) closePanel() else if (screen == Screen.HOME && !switching) mapExpanded = false else arriving { screen = Screen.HOME } }
            // make room for the keyboard only when it is this screen being typed into, not Maps beside it
            BoxWithConstraints(Modifier.fillMaxSize().background(Palette.Background).then(if (focused) Modifier.imePadding() else Modifier)) {
                // the car's own troubles need the plug; ice on the road only needs the temperature outside
                val notice = com.ct200h.launcher.car.topNotice(
                    car = if (carState.link == com.ct200h.launcher.car.Link.CONNECTED) com.ct200h.launcher.car.notice(carState.readings) else null,
                    ice = com.ct200h.launcher.car.notice(com.ct200h.launcher.car.CarReadings(), outsideC = freshTemp(reading?.celsius, reading?.atMs ?: 0L, clockMs)),
                    due = com.ct200h.launcher.car.dueNotice(settings.reminders, clock.toLocalDate()),
                    offline = com.ct200h.launcher.car.offlineNotice(offlineFor),
                )
                // a notice that can be acted on is a button: low fuel shows the fuel stations nearby
                val noticeAction: (() -> Unit)? = notice?.title?.let { title ->
                    val what = com.ct200h.launcher.car.noticeSearch(title)
                    when {
                        what != null -> ({ searchNear(what) })
                        // no internet: straight to the list of networks, where the hotspot can be joined
                        com.ct200h.launcher.car.noticeOpensNetworks(title) -> ({ openNetworks() })
                        else -> null
                    }
                }
                CompositionLocalProvider(LocalU provides maxWidth / 100, com.ct200h.launcher.ui.home.LocalNotice provides notice?.title, com.ct200h.launcher.ui.home.LocalNoticeAction provides noticeAction) {
                    if (settingsLoaded && !settings.setupDone) {
                        SetupFlow(
                            resumes = resumes,
                            apps = allApps.filter { it.pkg != packageName }.sortedBy { it.label.lowercase() },
                            iconFor = appsRepo::icon,
                            actions = setupActions,
                            onFinished = { lifecycleScope.launch { prefs.setSetupDone() } },
                        )
                    } else if (settingsLoaded) Box(Modifier.fillMaxSize()) { Shell(current = screen, lit = railLit ?: when (pendingPick) { Slot.MUSIC -> RailItem.MUSIC; Slot.PHONE -> RailItem.PHONE; Slot.CAMERA -> RailItem.CAMERA; else -> null }, onRail = ::onRail, bar = {
                        com.ct200h.launcher.ui.BottomBar(
                            now = now, speedKmh = carState.readings.speedKmh ?: fix?.speedKmh, limit = if (settings.speedLimit) limit else null, volume = volume,
                            actions = com.ct200h.launcher.ui.BarActions(
                                onPrev = keepNav(nowPlaying::previous), onPlayPause = nowPlaying::playPause, onNext = nowPlaying::next,
                                onQuieter = keepNav { nudgeVolume(android.media.AudioManager.ADJUST_LOWER) },
                                onLouder = keepNav { nudgeVolume(android.media.AudioManager.ADJUST_RAISE) },
                                onOpenMusic = { onRail(RailItem.MUSIC) }, onOpenCar = { onRail(RailItem.CAR) },
                                onMute = keepNav(::toggleMute),
                            ),
                            muted = muted,
                        )
                    }) {
                        // Home stays alive underneath so its map is never rebuilt.
                        HomeScreen(
                                    date = formatDate(clock.toLocalDate()),
                                    temp = formatTemp(freshTemp(reading?.celsius, reading?.atMs ?: 0L, clockMs), reading?.sky),
                                    time = formatTime(clock.toLocalTime()),
                                    fix = fix,
                                    online = online,
                                    now = now,
                                    art = art,
                                    musicLabel = settings.slots[Slot.MUSIC]?.let(appsRepo::label) ?: "Music",
                                    home = settings.home,
                                    work = settings.work,
                                    mapExpanded = mapExpanded,
                                    // where the unit can show Google Maps inside this screen, a tap on the map opens it there;
                                    // otherwise the tap enlarges this screen's own map
                                    onExpandMap = { if (appLauncher.windowsAllowed()) openSlot(Slot.NAV) else mapExpanded = true },
                                    onCollapseMap = { mapExpanded = false },
                                    onOpenNav = { openSlot(Slot.NAV) },
                                    onOpenMusic = ::openMusic,
                                    onPlayPause = keepNav(nowPlaying::playPause),
                                    onNext = keepNav(nowPlaying::next),
                                    onPrev = nowPlaying::previous,
                                    onGo = ::navigate,
                                    homeTime = com.ct200h.launcher.status.driveTimeText(drives[true]),
                                    workTime = com.ct200h.launcher.status.driveTimeText(drives[false]),
                                    externalMap = appLauncher.windowsAllowed() && (settings.slots[Slot.NAV] ?: GOOGLE_MAPS) in installed(),
                                )
                        AnimatedVisibility(
                            visible = screen != Screen.HOME,
                            enter = fadeIn(tween(if (appLauncher.windowsAllowed()) 0 else 150)), exit = fadeOut(tween(if (appLauncher.windowsAllowed()) 0 else 150)),
                        ) {
                            val shown = remember { mutableStateOf(screen) }
                            if (screen != Screen.HOME) shown.value = screen
                            Box(Modifier.fillMaxSize().background(Palette.Background).plainClick("Screen") { }) {
                                if (shown.value == Screen.CAR) CarScreen(
                                    date = formatDate(clock.toLocalDate()),
                                    temp = formatTemp(freshTemp(reading?.celsius, reading?.atMs ?: 0L, clockMs), reading?.sky),
                                    time = formatTime(clock.toLocalTime()),
                                    state = carState,
                                    trips = settings.trips,
                                    onResetTrip = car::resetTrip,
                                )
                                else if (shown.value == Screen.APPS) AppsScreen(
                                    apps = visibleApps(allApps, settings.hidden, packageName),
                                    iconFor = appsRepo::icon,
                                    onOpen = { openApp(it) },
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
                                    notOnMap = driveTimes.missing.collectAsStateWithLifecycle().value,
                                    actions = settingsActions,
                                )
                            }
                        }
                        if (wifiOpen) {
                            androidx.compose.runtime.LaunchedEffect(Unit) { watchWifi() }
                            com.ct200h.launcher.ui.settings.WifiPicker(
                                networks = wifiList, wifiOn = wifiOn, message = wifiMessage,
                                onJoin = ::joinWifi,
                                onDismiss = { if (screen == Screen.HOME) arriving { wifiOpen = false } else wifiOpen = false },
                            )
                        }
                        pendingPick?.let { slot ->
                            // for the map's slot only apps that can show a place are offered: whatever is chosen is
                            // shown in the map's frame, so a mail or music app there would be a mistake
                            val able = remember(slot, allApps.size) { if (slot == Slot.NAV) appLauncher.navigators() else emptySet() }
                            AppPicker(
                                title = pickerTitle(slot),
                                apps = allApps.filter { it.pkg != packageName && (able.isEmpty() || it.pkg in able) }.sortedBy { it.label.lowercase() },
                                iconFor = appsRepo::icon,
                                onPick = { pkg -> assign(slot, pkg) },
                                onDismiss = { pendingPick = null; openAfterPick = true },
                            )
                        }
                    }
                    val onNotice by androidx.compose.runtime.rememberUpdatedState(noticeAction)
                    // a strip along the top opens the panel: tap it, or drag down from it
                    if (settingsLoaded && settings.setupDone && !panelOpen) Box(
                        // On Home and Car the strip covers the date line. Settings and Apps have lists and a search box that
                        // reach the top, so there it is only a thin edge and never takes a touch meant for them.
                        Modifier.fillMaxWidth().padding(start = com.ct200h.launcher.ui.theme.u(8f))
                            .height(com.ct200h.launcher.ui.theme.u(if (screen == Screen.HOME || screen == Screen.CAR) 4.5f else 1.2f))
                            .pointerInput(Unit) { detectVerticalDragGestures { _, dy -> if (dy > 6f && !panelOpen) leaving { panelOpen = true } } }
                            .pointerInput(Unit) {
                                val shift = com.ct200h.launcher.ui.home.NoticeSpot
                                val left = size.width.let { window.decorView.width - it }.toFloat()
                                detectTapGestures { at ->
                                    // a touch on a notice that can be acted on belongs to the notice, not to the panel
                                    val spot = shift.bounds?.inflate(18f)
                                    val act = onNotice
                                    if (act != null && spot != null && spot.contains(androidx.compose.ui.geometry.Offset(at.x + left, at.y))) act() else leaving { panelOpen = true }
                                }
                            },
                    )
                    androidx.compose.animation.AnimatedVisibility(
                        panelOpen,
                        enter = if (appLauncher.windowsAllowed()) androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(0)) else androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(260)) { -it / 3 } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)),
                        exit = if (appLauncher.windowsAllowed()) androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(0)) else androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(200)) { -it / 3 } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)),
                    ) {
                        com.ct200h.launcher.ui.QuickPanel(
                            brightness = handBrightness ?: 1f,
                            onBrightness = { v -> handBrightness = v.coerceAtLeast(0.05f); applyBrightness() },
                            volume = volume, onVolume = ::volumeTo,
                            shortcuts = listOf(
                                com.ct200h.launcher.ui.Shortcut(if (wifiOn) "Wi-Fi on" else "Wi-Fi off", keepOpen = isOwner) { toggleWifi() },
                                com.ct200h.launcher.ui.Shortcut(if (bluetoothOn) "Bluetooth on" else "Bluetooth off", keepOpen = isOwner) { toggleBluetooth() },
                                com.ct200h.launcher.ui.Shortcut("Networks") { openNetworks() },
                                com.ct200h.launcher.ui.Shortcut("Screen off") { restScreen() },
                                com.ct200h.launcher.ui.Shortcut("Sound") { openSystem(android.provider.Settings.ACTION_SOUND_SETTINGS) },
                                com.ct200h.launcher.ui.Shortcut("Display") { openSystem(android.provider.Settings.ACTION_DISPLAY_SETTINGS) },
                                com.ct200h.launcher.ui.Shortcut("Auto dim") { handBrightness = null; applyBrightness() },
                            ) + if (isOwner) listOf(com.ct200h.launcher.ui.Shortcut("Android bars") { releaseTheBars() }) else emptyList(),
                            onClose = ::closePanel,
                            recent = recentApps.map { pkg -> com.ct200h.launcher.ui.Shortcut(appsRepo.label(pkg) ?: pkg) { openApp(pkg) } },
                            notes = notesNow.map { n ->
                                com.ct200h.launcher.ui.Shortcut(listOf(appsRepo.label(n.pkg) ?: "", n.title, n.text).filter { it.isNotBlank() }.joinToString("   ")) {
                                    openNotice(n.open)
                                }
                            },
                        )
                    }
                    if (screenOff) com.ct200h.launcher.ui.ScreenOff(formatTime(clock.toLocalTime()), ::wakeScreen)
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
            setNightDim = { on -> lifecycleScope.launch { prefs.setNightDim(on) } },
            setSpeedLimit = { on -> lifecycleScope.launch { prefs.setSpeedLimit(on) } },
            setLouderAtSpeed = { on -> lifecycleScope.launch { prefs.setLouderAtSpeed(on) } },
            setTouchSound = { on -> lifecycleScope.launch { prefs.setTouchSound(on) } },
            setDriveTimes = { on -> lifecycleScope.launch { prefs.setDriveTimes(on) } },
            setDue = { kind, due -> lifecycleScope.launch { prefs.setDue(kind, due) } },
            openMediaAccess = { openSystem(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) },
            requestLocation = ::requestLocation,
            openHomeSettings = { openSystem(android.provider.Settings.ACTION_HOME_SETTINGS) },
            openAndroidSettings = { openSystem(android.provider.Settings.ACTION_SETTINGS) },
            pairedPlugs = obd::pairedPlugs,
            bluetoothAllowed = obd::hasPermission,
            requestBluetooth = { bluetoothRequest.launch(Manifest.permission.BLUETOOTH_CONNECT) },
            choosePlug = { plug -> lifecycleScope.launch { prefs.setPlug(plug.address, plug.name) } },
            openBluetoothSettings = { openSystem(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS) },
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
        if (openAfterPick) openApp(pkg)
        openAfterPick = true
    }

    private fun onRail(item: RailItem) {
        android.util.Log.i("Switch", "rail $item")
        pendingPick = null
        // any choice on the rail puts the windowed navigation app away first
        hideNav()
        railLit = if (item == RailItem.MUSIC || item == RailItem.PHONE || item == RailItem.CAMERA) item else null
        if (railLit != null) lifecycleScope.launch { kotlinx.coroutines.delay(1400); railLit = null }
        when (item) {
            // while another switch is still finishing, "already on Home" cannot be trusted: it takes its turn like any other
            RailItem.HOME -> if (screen == Screen.HOME && !switching) mapExpanded = false else arriving { screen = Screen.HOME }
            RailItem.CAR -> {
                // while a picture is held over the switch, the car waits behind it instead of arriving unseen
                leaving { com.ct200h.launcher.ui.car.CarStage.holdNext = held; screen = Screen.CAR }
            }
            RailItem.APPS -> leaving { screen = Screen.APPS }
            RailItem.SETTINGS -> leaving { focusAddress = null; screen = Screen.SETTINGS }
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
            is Target.App -> if (!openApp(target.pkg)) pendingPick = slot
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
        if (!appLauncher.navigateTo(place.address, nav, frameFor(nav))) pendingPick = Slot.NAV
        else if (appLauncher.windowsAllowed()) { windowedNav = nav; ShellService.framed = nav; screen = Screen.HOME; navFront = true; ShellService.adorn(true) }
    }

    /** The list of Wi-Fi networks: in owner mode this screen's own, which can join them; otherwise Android's. */
    private fun openNetworks() {
        if (isOwner) { wifiMessage = null; if (navFront) leaving { wifiOpen = true } else wifiOpen = true }
        else openSystem(android.provider.Settings.ACTION_WIFI_SETTINGS)
    }

    /** Shows places of one kind near the car on the map, in the frame where the unit allows it. */
    private fun searchNear(what: String) {
        val nav = settings.slots[Slot.NAV] ?: GOOGLE_MAPS
        if (!appLauncher.searchNearby(what, nav, frameFor(nav))) { pendingPick = Slot.NAV; return }
        if (appLauncher.windowsAllowed()) arriving { windowedNav = nav; ShellService.framed = nav; screen = Screen.HOME }
    }

    /**
     * Opens what a notification leads to. Recent Android only lets that through when the app passing it on
     * says it may, which this screen, being the one in front, is entitled to do.
     */
    private fun openNotice(open: android.app.PendingIntent?) {
        if (open == null) return
        goingAway()
        val options = android.app.ActivityOptions.makeBasic().apply {
            if (android.os.Build.VERSION.SDK_INT >= 34) pendingIntentBackgroundActivityStartMode = android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
        }.toBundle()
        val sent = runCatching { open.send(this, 0, null, null, null, null, options) }.isSuccess
        if (!sent) { away = false; syncNav() }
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
        LauncherApp.showing(this, true)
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

    override fun onPause() {
        super.onPause()
        wasLeft = true
        lendHome()
        ShellService.adorn(false)
    }

    /** With a windowed app beside it this screen is never paused; this is how it learns a touch brought it forward. */
    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        // the map has come to the front: let it be drawn, then take the held picture away
        if (!isTopResumedActivity && awaitingMap) afterFrames(9) { awaitingMap = false; uncover() }
        inFront = isTopResumedActivity
        if (isTopResumedActivity) {
            navFront = false; resumes++
            // this screen is in front now; give it a moment to be shown before the picture over it goes
            whenShown(window.decorView, extra = 2) { uncover() }
        }
    }

    override fun onResume() {
        super.onResume()
        // back from whatever was opened: the map may return
        if (wasLeft) { wasLeft = false; away = false }
        location.start()
        nowPlaying.refresh()
        tickClock()
        ownTheBars()
        hideSystemBars()
        readVolume()
        readRadios()
        resumes++
    }

    override fun onStop() {
        super.onStop()
        // another app has the whole screen now; if this process ends, it must not push in front of it.
        // An older copy of this screen being put away must not say so on behalf of the one now showing.
        if (current === this) LauncherApp.showing(this, false)
        try { unregisterReceiver(clockReceiver) } catch (e: IllegalArgumentException) { }
        nowPlaying.pause()
        appsRepo.stop()
        location.stop()
        connectivity.stop()
    }

    override fun onDestroy() {
        if (current === this) current = null
        super.onDestroy()
        nowPlaying.stop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // lets the launch animation be shown again on request, for demonstrating it
        if (intent.getBooleanExtra("replay_intro", false)) { screen = Screen.HOME; introDone = false }
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            if (screenOff) { screenOff = false; applyBrightness() }
            // Home means the plain home screen: whatever of this screen's own was open over it is put away
            wifiOpen = false; panelOpen = false
            if (screen == Screen.HOME) mapExpanded = false
            screen = Screen.HOME
            pendingPick = null
            openAfterPick = true
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        focused = hasFocus
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    companion object {
        /** The home screen that is alive, for [ShellService] to hand touches to. */
        @Volatile var current: MainActivity? = null

        /** The intro plays once each time the unit starts, not each time Home is pressed. */
        var introPlayed = false
    }
}
