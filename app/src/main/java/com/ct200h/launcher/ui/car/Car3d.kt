package com.ct200h.launcher.ui.car

import android.content.Context
import android.graphics.BitmapFactory
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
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
private const val PITCH = 13f
private const val DISTANCE = 7.2
private const val LOOK_AT_HEIGHT = 0.62

/**
 * Draws the 3D car into a [TextureView]: a see-through silver body with the battery, cable,
 * motor, engine and drive shafts inside it, lit and animated according to [drive].
 *
 * Everything is created in [start] and released in [stop]. Creating it can fail on a
 * graphics chip the engine does not support; the caller catches that and shows pictures.
 */
class Car3d(context: Context, private val surface: TextureView) {
    private val assets = context.applicationContext.assets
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

    private val shown = mutableMapOf<Part, Look>()
    private val phase = mutableMapOf<Part, Float>()
    private val flowing = mutableMapOf<Part, Float>()
    private var lastFrame = 0L
    private var intro = 0f
    private var cellsShown = 1f
    private var bodyLook: MaterialInstance? = null
    private var running = false

    fun start() {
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
        view.bloomOptions = view.bloomOptions.apply { enabled = true; strength = 0.16f; levels = 6 }
        // linear tone mapping keeps the blue and green saturated instead of washing out to white
        view.colorGrading = ColorGrading.Builder().toneMapping(ColorGrading.ToneMapping.LINEAR).build(engine).also { owned += it }
        view.multiSampleAntiAliasingOptions = view.multiSampleAntiAliasingOptions.apply { enabled = true }

        val began = System.nanoTime()
        loadCar()
        android.util.Log.i("Car3d", "car loaded in ${(System.nanoTime() - began) / 1_000_000} ms")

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
        resume()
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
        pause()
        if (!::engine.isInitialized) return
        uiHelper.detach()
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
        val paint = assets.open("car3d/body.jpg").use { BitmapFactory.decodeStream(it) }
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

        for (part in Part.entries) {
            val instance = glow.createInstance().also { owned += it }
            instance.setParameter("bands", part.bands)
            instance.setParameter("level", 2f)
            dress(car, part.node, instance)
            parts[part] = instance
            shown[part] = IDLE
            phase[part] = 0f
            flowing[part] = 0f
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

    private fun read(path: String): ByteBuffer {
        val bytes = assets.open(path).use { it.readBytes() }
        return ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).apply { rewind() }
    }

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(nanos: Long) {
            if (!running) return
            choreographer.postFrameCallback(this)
            val dt = if (lastFrame == 0L) 0f else ((nanos - lastFrame) / 1e9f).coerceAtMost(0.1f)
            lastFrame = nanos
            update(dt)
            val chain = swapChain ?: return
            if (uiHelper.isReadyToRender && renderer.beginFrame(chain, nanos)) {
                renderer.render(view)
                renderer.endFrame()
            }
        }
    }

    /** Eases every part towards the look its mode asks for, and advances the running light. */
    private fun update(dt: Float) {
        // the whole car fades up once when it first appears
        intro = ease(intro, 1f, 2.2f, dt)
        bodyLook?.let { it.setParameter("rim", 0.55f * intro); it.setParameter("fill", 0.15f * intro) }
        cellsShown = ease(cellsShown, cells, 2f, dt)
        parts[Part.BATTERY]?.setParameter("level", cellsShown)
        val wanted = looksFor(drive)
        for ((part, instance) in parts) {
            val now = shown.getValue(part)
            val to = wanted.getValue(part)
            val next = Look(
                Rgb(ease(now.colour.r, to.colour.r, 3f, dt), ease(now.colour.g, to.colour.g, 3f, dt), ease(now.colour.b, to.colour.b, 3f, dt)),
                ease(now.power, to.power, 3f, dt),
                ease(now.flow, to.flow, 2.5f, dt),
            )
            shown[part] = next
            phase[part] = (phase.getValue(part) + next.flow * dt) % 1000f
            val amount = ease(flowing.getValue(part), if (to.flow != 0f) 1f else 0f, 3f, dt)
            flowing[part] = amount
            instance.setParameter("color", next.colour.r, next.colour.g, next.colour.b)
            instance.setParameter("power", next.power * intro)
            instance.setParameter("flow", amount)
            instance.setParameter("phase", phase.getValue(part))
        }
        val y = Math.toRadians(yaw.toDouble())
        val p = Math.toRadians(PITCH.toDouble())
        camera.lookAt(
            DISTANCE * cos(p) * sin(y), LOOK_AT_HEIGHT + DISTANCE * sin(p), DISTANCE * cos(p) * cos(y),
            0.0, LOOK_AT_HEIGHT, 0.0,
            0.0, 1.0, 0.0,
        )
    }
}
