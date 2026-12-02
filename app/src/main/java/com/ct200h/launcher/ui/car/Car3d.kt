package com.ct200h.launcher.ui.car

import android.content.Context
import android.graphics.BitmapFactory
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceView
import com.ct200h.launcher.car.Drive
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import android.graphics.Bitmap
import android.graphics.Color
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.android.TextureHelper
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.sin

/** The angle the car rests at: front three quarters, nose to the right. */
internal const val HOME_YAW = 35f
/** The battery pack's two ends across the car, in the model's own units. */
private const val BATTERY_FROM = -0.50f
private const val BATTERY_TO = 0.50f
private const val PITCH = 13f
private const val DISTANCE = 7.2
private const val LOOK_AT_HEIGHT = 0.62
private val WARM_MODES = listOf(Drive.READY, Drive.REGEN, Drive.ENGINE, Drive.ELECTRIC)

/**
 * Draws the 3D car straight onto a [SurfaceView], which the system shows without redrawing the rest of the screen: a see-through silver body with the battery, cable,
 * motor, engine and drive shafts inside it, lit and animated according to [drive].
 *
 * The engine and the car are built once by [start], which also draws a few frames off screen
 * so that the first real frame does not have to wait for the graphics chip to prepare.
 * After that [attach] and [detach] put it on and take it off a screen in an instant.
 * Building it can fail on a chip the engine does not support; the caller then shows pictures.
 */
class Car3d(context: Context) {
    private val assets = context.applicationContext.assets
    private var files: Files? = null
    private var lastYaw = HOME_YAW

    /** Everything read from storage to build the car. Reading it is slow and needs no graphics, so it can be done on any thread. */
    class Files(val pieces: Map<String, ByteBuffer>, val paint: Bitmap)
    private val choreographer = Choreographer.getInstance()
    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private val displayHelper = DisplayHelper(context)

    private lateinit var engine: Engine
    private lateinit var renderer: Renderer
    private lateinit var scene: Scene
    private lateinit var view: View
    private lateinit var camera: Camera
    private var cameraEntity = 0
    private var swapChain: SwapChain? = null

    private lateinit var materials: UbershaderProvider
    private lateinit var loader: AssetLoader
    private lateinit var resources: ResourceLoader
    private var asset: FilamentAsset? = null
    private val owned = mutableListOf<Any>()
    private val parts = mutableMapOf<Part, MaterialInstance>()

    /** Where the camera sits round the car, in degrees. Any value; it wraps. */
    @Volatile var yaw = HOME_YAW
    @Volatile var drive = Drive.READY
    /** The share of the battery's cells to light, 0 to 1. */
    @Volatile var cells = 1f
    /** Road speed, for the wheels. */
    @Volatile var speedKmh = 0.0

    private val shown = mutableMapOf<Part, Look>()
    private val phase = mutableMapOf<Part, Float>()
    private val flowing = mutableMapOf<Part, Float>()
    private val solid = mutableMapOf<Part, Float>()
    private var lastFrame = 0L
    private var intro = 0f
    private var cellsShown = 1f
    private var bodyLook: MaterialInstance? = null
    private var wheelLook: MaterialInstance? = null
    private var floorLook: MaterialInstance? = null
    private var trimLook: MaterialInstance? = null
    private var road = 0f
    private var roadShown = 0f
    private var arrive = 0f
    private val wheels = mutableListOf<Pair<Int, FloatArray>>()
    private var wheelAngle = 0f
    private var wheelRate = 0f
    private var clock = 0f
    private var settled = Drive.READY
    private var previous = Drive.READY
    private var sinceChange = 10f
    private var running = false
    private var attached = false
    private var quality = Quality.FULL
    /** Standing by, unseen, until told to arrive. Never for long: see [frame]. */
    @Volatile private var waiting = false

    /** Starts the arrival of a car that was asked to wait. */
    fun go() { waiting = false }
    private var judging = false
    private var tick = 0
    private var statFrames = 0
    private var statDrawn = 0
    private var statSince = 0L
    private var warmChain: SwapChain? = null
    private var warmLeft = 0
    private var firstFrame = true
    private var attachedAt = 0L

    fun start(ready: Files? = null) {
        files = ready
        Gltfio.init()
        engine = Engine.create()
        renderer = engine.createRenderer()
        scene = engine.createScene()
        view = engine.createView()
        cameraEntity = EntityManager.get().create()
        camera = engine.createCamera(cameraEntity)
        view.scene = scene
        view.camera = camera
        renderer.clearOptions = renderer.clearOptions.apply { clear = true; clearColor = floatArrayOf(0f, 0f, 0f, 1f) }
        // no bloom: it cost several extra passes every frame for a glow that was barely visible
        view.bloomOptions = view.bloomOptions.apply { enabled = false }
        // linear tone mapping keeps the blue and green saturated instead of washing out to white
        view.colorGrading = ColorGrading.Builder().toneMapping(ColorGrading.ToneMapping.LINEAR).build(engine).also { owned += it }
        view.multiSampleAntiAliasingOptions = view.multiSampleAntiAliasingOptions.apply { enabled = true; sampleCount = 4 }
        // nothing here needs these, and each costs a pass on a small graphics chip
        view.antiAliasing = View.AntiAliasing.NONE
        view.dithering = View.Dithering.NONE
        view.ambientOcclusionOptions = view.ambientOcclusionOptions.apply { enabled = false }
        view.isPostProcessingEnabled = true
        view.isFrontFaceWindingInverted = false
        view.setShadowingEnabled(false)
        view.setScreenSpaceRefractionEnabled(false)
        view.renderQuality = view.renderQuality.apply { hdrColorBuffer = View.QualityLevel.LOW }
        // if the chip cannot keep up, draw at a slightly lower resolution rather than drop frames;
        // never far below full, because thin bright edges turn jagged quickly
        view.dynamicResolutionOptions = view.dynamicResolutionOptions.apply {
            enabled = true; homogeneousScaling = true; minScale = 0.8f; maxScale = 1f; quality = View.QualityLevel.HIGH
        }

        val began = System.nanoTime()
        loadCar()

        files = null
        warmUp()
        android.util.Log.i("Car3d", "car ready in ${(System.nanoTime() - began) / 1_000_000} ms")
    }

    /**
     * Draws a few frames to nowhere, one per screen refresh, so shaders and buffers are prepared
     * before anyone is watching. Nothing here waits for the graphics chip, so the screen stays live.
     */
    private fun warmUp() {
        warmChain = engine.createSwapChain(256, 256, 0L)
        view.viewport = Viewport(0, 0, 256, 256)
        camera.setProjection(30.0, 1.0, 0.3, 60.0, Camera.Fov.VERTICAL)
        warmLeft = WARM_MODES.size * 3
        choreographer.postFrameCallback(warm)
    }

    private val warm = object : Choreographer.FrameCallback {
        override fun doFrame(nanos: Long) {
            val chain = warmChain ?: return
            if (warmLeft <= 0) { endWarmUp(); return }
            // every look in turn, so each shader variant has been used once
            drive = WARM_MODES[(warmLeft - 1) / 3]
            intro = 1f
            update(1f)
            if (renderer.beginFrame(chain, nanos)) { renderer.render(view); renderer.endFrame() }
            warmLeft--
            choreographer.postFrameCallback(this)
        }
    }

    private fun endWarmUp() {
        choreographer.removeFrameCallback(warm)
        warmChain?.let { engine.destroySwapChain(it) }
        warmChain = null
        drive = Drive.READY
        intro = 0f
    }

    /** Puts the car on [surface] and starts drawing. The arrival sweep and fade play each time. */
    /** The view the car is being drawn into right now, if any. */
    @Volatile var shownOn: SurfaceView? = null
        private set

    fun attach(surface: SurfaceView) {
        detach()
        shownOn = surface
        endWarmUp()
        intro = 0f; arrive = 0f; firstFrame = true; attachedAt = System.nanoTime()
        waiting = CarStage.holdNext; CarStage.holdNext = false
        // the first stretch after arriving includes setting up, so it is not judged
        statFrames = 0; statDrawn = 0; statSince = 0L; judging = false
        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(window: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(window)
                surface.display?.let { displayHelper.attach(renderer, it) }
            }
            override fun onDetachedFromSurface() {
                displayHelper.detach()
                swapChain?.let { engine.destroySwapChain(it); engine.flushAndWait() }
                swapChain = null
            }
            override fun onResized(width: Int, height: Int) {
                view.viewport = Viewport(0, 0, width, height)
                camera.setProjection(30.0, width.toDouble() / height.coerceAtLeast(1), 0.3, 60.0, Camera.Fov.VERTICAL)
            }
        }
        uiHelper.isOpaque = true
        uiHelper.attachTo(surface)
        attached = true
        resume()
    }

    /** Takes the car off its screen and stops drawing. Everything stays ready for the next [attach]. */
    fun detach() {
        shownOn = null
        pause()
        if (attached) { uiHelper.detach(); attached = false }
    }

    fun resume() {
        if (running) return
        running = true
        lastFrame = 0L
        choreographer.postFrameCallback(frame)
    }

    fun pause() {
        running = false
        choreographer.removeFrameCallback(frame)
    }

    fun stop() {
        if (!::engine.isInitialized) return
        detach()
        endWarmUp()
        asset?.let { scene.removeEntities(it.entities); loader.destroyAsset(it) }
        if (::resources.isInitialized) resources.destroy()
        if (::loader.isInitialized) loader.destroy()
        if (::materials.isInitialized) materials.destroyMaterials()
        owned.filterIsInstance<MaterialInstance>().forEach { engine.destroyMaterialInstance(it) }
        owned.filterIsInstance<Material>().forEach { engine.destroyMaterial(it) }
        owned.filterIsInstance<Texture>().forEach { engine.destroyTexture(it) }
        engine.destroyView(view)
        owned.filterIsInstance<ColorGrading>().forEach { engine.destroyColorGrading(it) }
        engine.destroyScene(scene)
        engine.destroyRenderer(renderer)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroy()
    }

    private fun loadCar() {
        materials = UbershaderProvider(engine)
        loader = AssetLoader(engine, materials, EntityManager.get())
        resources = ResourceLoader(engine)
        val car = loader.createAsset(read("car3d/car.glb")) ?: error("car model did not load")
        resources.loadResources(car)
        car.releaseSourceData()
        asset = car
        scene.addEntities(car.entities)

        val xray = material("car3d/xray.filamat")
        val glow = material("car3d/glow.filamat")
        val paint = files?.paint ?: assets.open("car3d/body.jpg").use { BitmapFactory.decodeStream(it) }
        val texture = Texture.Builder()
            .width(paint.width).height(paint.height).levels(0xff)
            .sampler(Texture.Sampler.SAMPLER_2D).format(Texture.InternalFormat.SRGB8_A8)
            .build(engine).also { owned += it }
        TextureHelper.setBitmap(engine, texture, 0, paint)
        texture.generateMipmaps(engine)

        val body = xray.createInstance().also { owned += it }
        body.setParameter(
            "paint", texture,
            TextureSampler(TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR, TextureSampler.MagFilter.LINEAR, TextureSampler.WrapMode.REPEAT),
        )
        body.setParameter("tint", 0.78f, 0.84f, 0.95f)
        body.setParameter("rim", 0f)
        body.setParameter("fill", 0f)
        dress(car, "body", body)
        bodyLook = body

        // the wheels are plain silver, drawn see-through like the body, and each turns on its hub
        val silver = Texture.Builder().width(1).height(1).levels(1)
            .sampler(Texture.Sampler.SAMPLER_2D).format(Texture.InternalFormat.SRGB8_A8)
            .build(engine).also { owned += it }
        TextureHelper.setBitmap(engine, silver, 0, Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply { setPixel(0, 0, Color.rgb(150, 152, 158)) })
        val wheel = xray.createInstance().also { owned += it }
        wheel.setParameter("paint", silver, TextureSampler())
        wheel.setParameter("tint", 0.78f, 0.84f, 0.95f)
        wheel.setParameter("rim", 0f)
        wheel.setParameter("fill", 0f)
        wheelLook = wheel
        val transforms = engine.transformManager
        // grille, badges and fog lamp rings: fine bright lines on the body, drawn like the wheels
        val trim = xray.createInstance().also { owned += it }
        trim.setParameter("paint", silver, TextureSampler())
        trim.setParameter("tint", 0.86f, 0.90f, 1.0f)
        trim.setParameter("rim", 0f); trim.setParameter("fill", 0f)
        trimLook = trim
        if (car.getFirstEntityByName("trim") != 0) dress(car, "trim", trim)
        for (name in listOf("wheel_fl", "wheel_fr", "wheel_rl", "wheel_rr")) {
            dress(car, name, wheel)
            val entity = car.getFirstEntityByName(name)
            wheels += entity to transforms.getTransform(transforms.getInstance(entity), FloatArray(16))
        }

        val floor = material("car3d/floor.filamat").createInstance().also { owned += it }
        floor.setParameter("tint", 0.62f, 0.70f, 0.86f)
        floor.setParameter("glow", 0f); floor.setParameter("lines", 0f); floor.setParameter("scroll", 0f)
        dress(car, "floor", floor)
        floorLook = floor

        for (part in Part.entries) {
            val instance = glow.createInstance().also { owned += it }
            instance.setParameter("bands", part.bands)
            instance.setParameter("level", 2f)
            instance.setParameter("lead", 1f)
            instance.setParameter("slotMin", if (part == Part.BATTERY) BATTERY_FROM else 0f)
            instance.setParameter("slotMax", if (part == Part.BATTERY) BATTERY_TO else 1f)
            dress(car, part.node, instance)
            parts[part] = instance
            shown[part] = IDLE
            phase[part] = 0f
            flowing[part] = 0f
            solid[part] = 0f
            instance.setDepthWrite(false)
        }
    }

    private fun dress(car: FilamentAsset, node: String, instance: MaterialInstance) {
        val entity = car.getFirstEntityByName(node)
        check(entity != 0) { "the car model has no part called $node" }
        val renderables = engine.renderableManager
        val renderable = renderables.getInstance(entity)
        for (i in 0 until renderables.getPrimitiveCount(renderable)) renderables.setMaterialInstanceAt(renderable, i, instance)
        renderables.setCulling(renderable, false)
    }

    private fun material(path: String): Material {
        val bytes = read(path)
        return Material.Builder().payload(bytes, bytes.remaining()).build(engine).also { owned += it }
    }

    private fun read(path: String): ByteBuffer = files?.pieces?.get(path) ?: read(assets, path)

    companion object {
        private val PIECES = listOf("car3d/car.glb", "car3d/xray.filamat", "car3d/glow.filamat", "car3d/floor.filamat")

        private fun read(assets: android.content.res.AssetManager, path: String): ByteBuffer {
            val bytes = assets.open(path).use { it.readBytes() }
            return ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).apply { rewind() }
        }

        /** Reads the model, its shaders and its paint from storage. Safe on a background thread. */
        fun load(context: Context): Files {
            val assets = context.applicationContext.assets
            return Files(PIECES.associateWith { read(assets, it) }, assets.open("car3d/body.jpg").use { BitmapFactory.decodeStream(it) })
        }
    }

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(nanos: Long) {
            if (!running) return
            choreographer.postFrameCallback(this)
            // a waiting car is let go by itself after a moment, in case nobody says so
            if (waiting && nanos - attachedAt > 1_200_000_000L) waiting = false
            // the first frames after any pause are taken as one ordinary frame each, so the arrival never starts with a jump
            val dt = if (lastFrame == 0L || waiting) 0f else ((nanos - lastFrame) / 1e9f).coerceAtMost(0.034f)
            lastFrame = nanos
            update(dt)
            val chain = swapChain ?: return
            // at the lowest quality, and whenever the car is only drifting, every other refresh is drawn
            val turning = kotlin.math.abs(yaw - lastYaw) > 0.01f
            lastYaw = yaw
            val resting = atRest(sinceChange, wheelRate, flowing.values.any { it > 0.02f }, turning, arriving = arrive < 1f || intro < 0.99f)
            if ((quality == Quality.HALF || resting) && tick++ % 2 == 1) return
            // a plain count of frames drawn and frames the chip was too busy to take, every few seconds
            statFrames++
            if (statSince == 0L) statSince = nanos
            if (nanos - statSince > 4_000_000_000L) {
                val seconds = (nanos - statSince) / 1e9f
                android.util.Log.i("Car3d", "fps %.1f drawn, %.1f asked, %d skipped, quality %s".format(statDrawn / seconds, statFrames / seconds, statFrames - statDrawn, quality))
                // a chip that keeps refusing frames gets an easier picture rather than a stuttering one
                if (judging) use(nextQuality(quality, statDrawn, statFrames))
                judging = true
                statFrames = 0; statDrawn = 0; statSince = nanos
            }
            if (uiHelper.isReadyToRender && renderer.beginFrame(chain, nanos)) {
                statDrawn++
                renderer.render(view)
                renderer.endFrame()
                if (firstFrame) {
                    firstFrame = false
                    android.util.Log.i("Car3d", "first frame ${(System.nanoTime() - attachedAt) / 1_000_000} ms after attach")
                }
            }
        }
    }

    private fun use(next: Quality) {
        if (next == quality) return
        quality = next
        android.util.Log.i("Car3d", "quality lowered to $next")
        // smoothing edges after the fact costs far less than drawing every edge four times over
        view.multiSampleAntiAliasingOptions = view.multiSampleAntiAliasingOptions.apply { enabled = false }
        view.antiAliasing = View.AntiAliasing.FXAA
        view.dynamicResolutionOptions = view.dynamicResolutionOptions.apply { minScale = 0.65f }
    }

    /** Eases every part towards the look its mode asks for, and advances the running light. */
    private fun update(dt: Float) {
        // the whole car fades up once when it first appears
        intro = ease(intro, 1f, 2.2f, dt)
        bodyLook?.let { it.setParameter("rim", 0.55f * intro); it.setParameter("fill", 0.15f * intro) }
        cellsShown = ease(cellsShown, cells, 2f, dt)
        parts[Part.BATTERY]?.setParameter("level", cellsShown)
        wheelLook?.let { it.setParameter("rim", 0.42f * intro); it.setParameter("fill", 0.05f * intro) }
        trimLook?.let { it.setParameter("rim", 0.40f * intro); it.setParameter("fill", 0.26f * intro) }
        clock += dt

        // a new mode spreads along the path the energy takes rather than switching all at once
        val asked = drive
        if (asked != settled) { previous = settled; settled = asked; sinceChange = 0f }
        sinceChange += dt
        val before = looksFor(previous)
        val after = looksFor(settled)
        for ((part, instance) in parts) {
            val now = shown.getValue(part)
            val to = if (sinceChange >= lightDelay(settled, part)) after.getValue(part) else before.getValue(part)
            // lit parts breathe very slightly so a steady glow still feels alive
            val breath = if (to.power > IDLE.power) 1f + 0.05f * sin(clock * 1.7f + part.ordinal) else 1f
            val next = Look(
                Rgb(ease(now.colour.r, to.colour.r, 5f, dt), ease(now.colour.g, to.colour.g, 5f, dt), ease(now.colour.b, to.colour.b, 5f, dt)),
                ease(now.power, to.power, 5f, dt),
                ease(now.flow, to.flow, 3f, dt),
            )
            shown[part] = next
            phase[part] = (phase.getValue(part) + next.flow * flowPace(speedKmh) * dt) % 1000f
            if (to.flow != 0f) instance.setParameter("lead", if (to.flow > 0f) 1f else -1f)
            val amount = ease(flowing.getValue(part), if (to.flow != 0f) 1f else 0f, 3f, dt)
            flowing[part] = amount
            instance.setParameter("color", next.colour.r, next.colour.g, next.colour.b)
            instance.setParameter("power", next.power * intro * breath)
            instance.setParameter("flow", amount)
            val body = ease(solid.getValue(part), if (to.power > IDLE.power) 1f else 0f, 5f, dt)
            solid[part] = body
            instance.setParameter("solid", body)
            instance.setDepthWrite(body > 0.5f)
            instance.setParameter("phase", phase.getValue(part))
        }

        // wheels: speed eases so they wind up and down like the car would
        wheelRate = ease(wheelRate, wheelTurnRate(speedKmh), 1.6f, dt)
        wheelAngle = (wheelAngle - wheelRate * dt) % 360f
        val turn = Math.toRadians(wheelAngle.toDouble())
        val c = cos(turn).toFloat(); val sn = sin(turn).toFloat()
        val transforms = engine.transformManager
        for ((entity, rest) in wheels) {
            val m = rest.copyOf()
            // rotate about the hub's own side-to-side axis (z in the model file)
            for (row in 0..2) {
                val x = rest[row]; val yv = rest[4 + row]
                m[row] = x * c + yv * sn
                m[4 + row] = -x * sn + yv * c
            }
            transforms.setTransform(transforms.getInstance(entity), m)
        }

        // the ground: a pool of light under the car, and road marks that slide back with speed
        val metresPerSecond = (speedKmh / 3.6).toFloat().coerceAtLeast(0f)
        road = (road + metresPerSecond * 0.42f * 0.22f * dt) % 1000f
        roadShown = ease(roadShown, if (metresPerSecond > 0.5f) 1f else 0f, 1.5f, dt)
        floorLook?.let {
            it.setParameter("glow", intro)
            it.setParameter("lines", roadShown * intro)
            it.setParameter("scroll", road)
        }

        // the camera arrives with a slow sweep the first time, then drifts a few degrees so it never looks frozen
        arrive = (arrive + dt / 2.2f).coerceAtMost(1f)
        val away = 1f - settle(arrive)
        val drift = 2.5f * sin(clock * 0.35f)
        val y = Math.toRadians((yaw + drift - 46f * away).toDouble())
        val p = Math.toRadians((PITCH + 7f * away).toDouble())
        val reach = DISTANCE + 2.4 * away
        bodyLook?.setParameter("middle", reach.toFloat())
        wheelLook?.setParameter("middle", reach.toFloat())
        trimLook?.setParameter("middle", reach.toFloat())
        camera.lookAt(
            reach * cos(p) * sin(y), LOOK_AT_HEIGHT + reach * sin(p), reach * cos(p) * cos(y),
            0.0, LOOK_AT_HEIGHT, 0.0,
            0.0, 1.0, 0.0,
        )
    }
}
