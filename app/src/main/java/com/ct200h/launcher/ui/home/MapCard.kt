package com.ct200h.launcher.ui.home

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ct200h.launcher.status.Fix
import com.ct200h.launcher.ui.AppIcons
import com.ct200h.launcher.ui.theme.Label
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.u
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.Style

private const val ZOOM = 15.0
private const val STORE = "map"

/**
 * A live map that follows the car. It is for orientation only: it takes no gestures,
 * and a tap anywhere on it opens the navigation app.
 */
@Composable
fun MapCard(fix: Fix?, online: Boolean, onOpenNav: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var tilesShown by remember { mutableStateOf(false) }
    val latestFix = remember { mutableStateOf(fix) }
    if (fix != null) latestFix.value = fix
    val latest = latestFix.value

    // Created defensively: on a unit whose graphics driver cannot run the map, the home
    // screen must still open, just without it.
    val mapView: MapView? = remember {
        try {
        MapLibre.getInstance(context.applicationContext)
        val start = lastPosition(context)
        val options = MapLibreMapOptions.createFromAttributes(context)
            .camera(
                CameraPosition.Builder()
                    .target(start ?: LatLng(48.0, 14.0))
                    .zoom(if (start == null) 3.0 else ZOOM)
                    .build()
            )
            .textureMode(true)
        MapView(context, options).apply {
            onCreate(null)
            addOnDidFinishRenderingMapListener { fully -> if (fully) tilesShown = true }
            getMapAsync { m ->
                m.uiSettings.setAllGesturesEnabled(false)
                m.uiSettings.isLogoEnabled = false
                m.uiSettings.isAttributionEnabled = false
                m.uiSettings.isCompassEnabled = false
                m.setStyle(Style.Builder().fromUri("asset://map_style_dark.json"))
                map = m
            }
        }
        } catch (t: Throwable) {
            null
        }
    }

    DisposableEffect(lifecycle) {
        if (mapView == null) return@DisposableEffect onDispose { }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(map, fix?.lat, fix?.lon) {
        val m = map ?: return@LaunchedEffect
        val here = fix ?: return@LaunchedEffect
        val target = LatLng(here.lat, here.lon)
        m.animateCamera(CameraUpdateFactory.newLatLngZoom(target, ZOOM), 800)
    }
    DisposableEffect(Unit) {
        onDispose { latest?.let { savePosition(context, LatLng(it.lat, it.lon)) } }
    }

    Box(modifier.clip(RoundedCornerShape(u(2f))).background(Palette.MapLand)) {
        if (mapView != null) AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        val covered = mapView != null && !online && !tilesShown
        if (covered) {
            Box(Modifier.fillMaxSize().background(Palette.MapLand))
        }
        if (fix != null || covered) {
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Marker(fix?.bearing)
            }
        }
        if (covered) {
            Label(
                "Map needs internet", 1.5f, Palette.TextSecondary,
                modifier = Modifier.align(Alignment.Center).padding(top = u(7f)),
            )
        }
        Box(Modifier.fillMaxSize().plainClick("Open navigation", onOpenNav))
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(u(1.6f))
                .clip(RoundedCornerShape(u(3f)))
                .background(Palette.Pill)
                .plainClick("Where to", onOpenNav)
                .padding(start = u(1.6f), end = u(2.2f), top = u(1.3f), bottom = u(1.3f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(u(1.1f)),
        ) {
            Image(
                AppIcons.Search, contentDescription = null, modifier = Modifier.size(u(2.4f)),
                colorFilter = ColorFilter.tint(Palette.TextSoft),
            )
            Label("Where to?", 1.6f, Palette.TextSoft)
        }
    }
}

/** The car: a soft accent halo, a white disc, and an arrow pointing the way it is heading. */
@Composable
private fun Marker(bearing: Float?) {
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier.size(u(3f)).clip(CircleShape).background(Palette.Accent.copy(alpha = 0.18f)))
        Box(Modifier.size(u(1.5f)).clip(CircleShape).background(Color.White))
        Image(
            AppIcons.NavFilled, contentDescription = null,
            modifier = Modifier.size(u(1f)).rotate(bearing ?: 0f),
            colorFilter = ColorFilter.tint(Palette.Accent),
        )
    }
}

private fun lastPosition(context: Context): LatLng? {
    val p = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
    if (!p.contains("lat")) return null
    return LatLng(p.getFloat("lat", 0f).toDouble(), p.getFloat("lon", 0f).toDouble())
}

private fun savePosition(context: Context, at: LatLng) {
    context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit()
        .putFloat("lat", at.latitude.toFloat()).putFloat("lon", at.longitude.toFloat()).apply()
}
