package com.ct200h.launcher.ui.car

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import android.view.TextureView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.ct200h.launcher.R
import com.ct200h.launcher.car.Drive
import androidx.compose.ui.graphics.StrokeCap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val PICTURE_RATIO = 1800f / 1016f

/** The picture of the car for each way it can be driving. */
@DrawableRes
internal fun renderFor(drive: Drive): Int = when (drive) {
    Drive.ELECTRIC -> R.drawable.car_electric
    Drive.ENGINE -> R.drawable.car_engine
    Drive.REGEN -> R.drawable.car_regen
    Drive.CHARGING -> R.drawable.car_charging
    Drive.READY, Drive.UNKNOWN -> R.drawable.car_ready
}

private fun Tint.color(): Color = when (this) {
    Tint.ELECTRIC -> Color(0xFF6FA8FF)
    Tint.RECOVERY -> Color(0xFF5BE3B8)
    Tint.ENGINE -> Color(0xFFFFFFFF)
}

/**
 * The car, drawn live in 3D. Dragging sideways spins it freely all the way round, with the
 * lit parts and running light visible from every side. Left alone it turns back to its
 * resting angle. If the 3D engine cannot start on this screen, the pictures are shown instead.
 */
@Composable
fun CarRender(drive: Drive, batteryPct: Double?, speedKmh: Double?, modifier: Modifier = Modifier) {
    var failed by remember { mutableStateOf(false) }
    if (failed) { CarPictures(drive, modifier); return }

    val scope = rememberCoroutineScope()
    val yaw = remember { Animatable(HOME_YAW) }
    var width by remember { mutableStateOf(0f) }
    var touched by remember { mutableStateOf(0) }
    var car by remember { mutableStateOf<Car3d?>(null) }

    LaunchedEffect(touched) {
        if (touched == 0) return@LaunchedEffect
        delay(8000)
        yaw.animateTo(yaw.value + shortestTurn(yaw.value, HOME_YAW), tween(1800, easing = FastOutSlowInEasing))
    }
    car?.let { it.yaw = yaw.value; it.drive = drive; it.cells = cellsLit(batteryPct); it.speedKmh = speedKmh ?: 0.0 }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, car) {
        val watcher = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) car?.resume()
            if (event == Lifecycle.Event.ON_PAUSE) car?.pause()
        }
        lifecycle.addObserver(watcher)
        onDispose { lifecycle.removeObserver(watcher) }
    }

    val perWidth = 300f
    Box(
        modifier.onSizeChanged { width = it.width.toFloat() }.draggable(
            rememberDraggableState { dx -> scope.launch { yaw.snapTo(yaw.value - dx / width.coerceAtLeast(1f) * perWidth) } },
            Orientation.Horizontal,
            onDragStarted = { touched++ },
            onDragStopped = { velocity ->
                touched++
                yaw.animateDecay(-velocity / width.coerceAtLeast(1f) * perWidth, exponentialDecay(frictionMultiplier = 1.6f))
            },
        ),
    ) {
        AndroidView(
            factory = { context ->
                TextureView(context).also { surface ->
                    val made = Car3d(context, surface)
                    try { made.start(); car = made } catch (problem: Throwable) {
                        runCatching { made.stop() }
                        failed = true
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
            onRelease = { car?.let { runCatching { it.stop() } }; car = null },
        )
    }
}

/**
 * The car as pictures, used when live 3D is not available. The engine, motor and battery
 * are lit by mode and light runs along the cable at the main angle.
 *
 * Dragging sideways carries the view most of the way round the car. Left alone for a few seconds it
 * glides back to its main angle, which is the only one the moving light is drawn for.
 */
@Composable
private fun CarPictures(drive: Drive, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val frames = remember { TurntableFrames(context) }
    val scope = rememberCoroutineScope()
    val turns = remember { Animatable(0f).apply { updateBounds(0f, 1f) } }
    var width by remember { mutableStateOf(0f) }
    var touched by remember { mutableStateOf(0) }

    val frame = if (frames.count > 0) frameFor(turns.value, frames.count) else 0
    val home = frame == 0
    val homeAlpha by animateFloatAsState(if (home) 1f else 0f, tween(350), label = "home")

    // glide back to the main angle once the car has been left alone
    LaunchedEffect(touched) {
        if (touched == 0) return@LaunchedEffect
        delay(6000)
        turns.animateTo(0f, tween(1600, easing = FastOutSlowInEasing))
    }

    val drag = if (frames.count == 0) Modifier else Modifier.draggable(
        rememberDraggableState { dx -> scope.launch { turns.snapTo(sweepAfterDrag(turns.value, dx, width)) } },
        Orientation.Horizontal,
        onDragStarted = { touched++ },
        onDragStopped = { velocity ->
            touched++
            turns.animateDecay(-velocity / width.coerceAtLeast(1f) * 0.7f, exponentialDecay(frictionMultiplier = 2.2f))
        },
    )

    Box(modifier.then(drag), contentAlignment = Alignment.Center) {
        Box(Modifier.aspectRatio(PICTURE_RATIO).onSizeChanged { width = it.width.toFloat() }) {
            if (homeAlpha < 1f) {
                TurnedCar(frames, Drive.READY, frame)
                Crossfade(drive, Modifier.fillMaxSize(), animationSpec = tween(900), label = "turned") { shown ->
                    if (folderFor(shown) != "ready") TurnedCar(frames, shown, frame)
                }
            }
            if (homeAlpha > 0f) HomeCar(drive, Modifier.fillMaxSize().graphicsLayer { alpha = homeAlpha })
        }
    }
}

/** The car from its main angle: the sharp pictures, breathing, with the moving light. */
@Composable
private fun HomeCar(drive: Drive, modifier: Modifier) {
    val clock = rememberInfiniteTransition(label = "car")
    val travel by clock.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1700, easing = LinearEasing)), label = "travel",
    )
    val breath by clock.animateFloat(
        0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "breath",
    )
    Box(modifier) {
        Image(painterResource(R.drawable.car_ready), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        Crossfade(drive, Modifier.fillMaxSize(), animationSpec = tween(900), label = "mode") { shown ->
            if (renderFor(shown) != R.drawable.car_ready) {
                Image(
                    painterResource(renderFor(shown)), null,
                    Modifier.fillMaxSize().graphicsLayer { alpha = 0.86f + 0.14f * sin(breath * 2f * PI.toFloat()) },
                    contentScale = ContentScale.Fit,
                )
            }
            val flows = flowsFor(shown)
            if (flows.isNotEmpty()) Canvas(Modifier.fillMaxSize()) { flows.forEach { drawFlow(it, travel) } }
        }
    }
}

/** One picture of the car from part way round. Keeps the last one up while the next loads. */
@Composable
private fun TurnedCar(frames: TurntableFrames, drive: Drive, frame: Int) {
    var picture by remember(drive) { mutableStateOf(frames.cached(drive, frame)) }
    LaunchedEffect(drive, frame) {
        frames.load(drive, frame)?.let { picture = it }
        for (step in 1..6) {
            if (frame + step < frames.count) frames.load(drive, frame + step)
            if (frame - step >= 0) frames.load(drive, frame - step)
        }
    }
    picture?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
}

/**
 * Light running along one path as soft bands that travel from its first point to its last.
 * The bands are one continuous wave, so the loop has no visible start or end.
 */
private fun DrawScope.drawFlow(flow: Flow, travel: Float, strength: Float = 1f) {
    val color = flow.tint.color()
    val length = pathLength(flow.path)
    val bands = (length / 0.075f).toInt().coerceAtLeast(1)
    val samples = (length * 420f).toInt().coerceIn(24, 120)
    val width = size.width * (if (flow.tint == Tint.ENGINE) 0.006f else 0.008f)
    var previous = pointAlong(flow.path, 0f)
    for (i in 1..samples) {
        val s = i.toFloat() / samples
        val p = pointAlong(flow.path, s)
        val wave = 0.5f + 0.5f * cos(2f * PI.toFloat() * (s * bands - travel))
        val ends = (minOf(s, 1f - s) / 0.1f).coerceIn(0f, 1f)
        val light = wave * wave * wave * ends * strength
        if (light > 0.01f) {
            val a = Offset(previous.x * size.width, previous.y * size.height)
            val b = Offset(p.x * size.width, p.y * size.height)
            drawLine(color.copy(alpha = 0.22f * light), a, b, width * 2.6f, StrokeCap.Round, blendMode = BlendMode.Plus)
            drawLine(color.copy(alpha = 0.55f * light), a, b, width, StrokeCap.Round, blendMode = BlendMode.Plus)
            drawLine(Color.White.copy(alpha = 0.7f * light * light), a, b, width * 0.35f, StrokeCap.Round, blendMode = BlendMode.Plus)
        }
        previous = p
    }
}
