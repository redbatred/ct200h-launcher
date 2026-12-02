package com.ct200h.launcher

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout

/**
 * Home and Back, drawn by this home screen over other apps, so Android's own bar is not needed.
 * It shows only while another app is in front. It needs to be switched on once, as an
 * accessibility service, which is the only way Android lets an app press Back for the user.
 * It reads nothing from the screen.
 */
class ShellService : AccessibilityService() {
    private var pill: View? = null
    private var corners: View? = null
    private val catchers = mutableListOf<View>()
    private var cover: android.widget.ImageView? = null
    private var strip: android.widget.ImageView? = null

    companion object {
        /** The app the home screen is showing inside its own frame, if any. */
        @Volatile var framed: String? = null
        /** The running service, for the home screen to talk to. */
        @Volatile var instance: ShellService? = null
        /** What the home screen last asked for, kept so a service that starts later can catch up. */
        @Volatile var adornWanted = false
        fun adorn(on: Boolean) { adornWanted = on; instance?.adorn(on) }

        /**
         * The home screen's own picture of the strip just above the frame. The framed app's window reaches
         * up into that strip, where Android draws its window buttons; this picture lies over it so the
         * home screen is what shows there.
         */
        fun strip(picture: android.graphics.Bitmap) {
            val s = instance ?: return
            s.strip?.setImageBitmap(picture)
            s.strip?.visibility = if (s.adorned) View.VISIBLE else View.GONE
        }
        /**
         * Lays a picture of what the home screen is about to show over the frame, hiding the framed app
         * with exactly what will replace it; or, with null, takes that picture away again.
         */
        /** Shows [picture] over everything, or takes it away. [shown] runs once the picture has reached the glass. */
        fun cover(picture: android.graphics.Bitmap?, shown: (() -> Unit)? = null) {
            val lid = instance?.cover
            if (lid == null) { shown?.invoke(); return }
            if (picture != null) lid.setImageBitmap(picture)
            lid.visibility = if (picture != null) View.VISIBLE else View.GONE
            if (picture == null) lid.setImageDrawable(null)
            if (shown == null) return
            var done = false
            val once = Runnable { if (!done) { done = true; shown() } }
            if (android.os.Build.VERSION.SDK_INT >= 29 && lid.isAttachedToWindow) {
                lid.viewTreeObserver.registerFrameCommitCallback { lid.post(once) }
                lid.invalidate()
                lid.postDelayed(once, 120)
            } else lid.postDelayed(once, 50)
        }
    }

    override fun onServiceConnected() {
        instance = this
        val d = resources.displayMetrics.widthPixels / 100f      // the same unit the home screen lays out in
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { setColor(0xE6101317.toInt()); cornerRadius = d * 1.6f }
            setPadding(0, (d * 0.4f).toInt(), 0, (d * 0.4f).toInt())
        }
        val side = (d * 4.6f).toInt()
        box.addView(Glyph(this, home = true).apply { contentDescription = "Home"; setOnClickListener { goHome() } }, side, side)
        box.addView(Glyph(this, home = false).apply { contentDescription = "Back"; setOnClickListener { performGlobalAction(GLOBAL_ACTION_BACK) } }, side, side)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.START or Gravity.BOTTOM; x = (d * 0.8f).toInt(); y = (d * 1.6f).toInt() }
        box.visibility = View.GONE

        // an app shown inside the home screen has a square window; these four black pieces sit on
        // its corners so it has the same rounded shape as the home screen's own cards
        val bounds = if (android.os.Build.VERSION.SDK_INT >= 30) getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
            else android.graphics.Rect(0, 0, resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        val frame = com.ct200h.launcher.launch.navFrame(bounds.width(), bounds.height())
        val mask = Corners(this, radius = bounds.width() / 100f * 2f).apply { visibility = View.GONE }
        val maskParams = WindowManager.LayoutParams(
            frame.right - frame.left, frame.bottom - frame.top,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.START or Gravity.TOP; x = frame.left; y = frame.top }
        runCatching { getSystemService(WindowManager::class.java).addView(mask, maskParams); corners = mask }

        val bar = com.ct200h.launcher.launch.buttonBar(android.os.Build.VERSION.SDK_INT, resources.displayMetrics.density).coerceAtMost(frame.top)
        if (bar > 0) {
            val band = android.widget.ImageView(this).apply { scaleType = android.widget.ImageView.ScaleType.FIT_XY; visibility = View.GONE }
            val bandParams = WindowManager.LayoutParams(
                frame.right - frame.left, bar, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.OPAQUE,
            ).apply { gravity = Gravity.START or Gravity.TOP; x = frame.left; y = frame.top - bar }
            runCatching { getSystemService(WindowManager::class.java).addView(band, bandParams); strip = band }
        }

        // Touching the home screen beside a framed app would bring the home screen's window forward and
        // cover that app. These four clear panes lie over everything around the frame instead; they take
        // the touch and hand it to the home screen directly, so its window never moves.
        val w = bounds.width(); val h = bounds.height()
        val areas = listOf(
            android.graphics.Rect(0, 0, frame.left, h), android.graphics.Rect(frame.right, 0, w, h),
            android.graphics.Rect(frame.left, 0, frame.right, frame.top), android.graphics.Rect(frame.left, frame.bottom, frame.right, h),
        )
        for (area in areas) {
            val pane = object : View(this) {
                // A pane shows nothing. Saying so lets Android leave it out when it puts the screen together,
                // instead of blending a full sheet of clear pixels over the map on every frame the map draws.
                init { setWillNotDraw(true) }
                override fun onAttachedToWindow() { super.onAttachedToWindow(); parent?.requestTransparentRegion(this) }
                override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
                    val target = MainActivity.current?.window?.decorView ?: return false
                    val copy = android.view.MotionEvent.obtain(event)
                    copy.setLocation(event.rawX, event.rawY)
                    target.dispatchTouchEvent(copy)
                    copy.recycle()
                    return true
                }
            }.apply { visibility = View.GONE }
            val paneParams = WindowManager.LayoutParams(
                area.width(), area.height(), WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply { gravity = Gravity.START or Gravity.TOP; x = area.left; y = area.top }
            runCatching { getSystemService(WindowManager::class.java).addView(pane, paneParams); catchers += pane }
        }
        // a plain card the size of the frame, shown the instant the framed app has to go, so it is gone at
        // once for the eye while Android is still bringing the home screen forward over it
        val lid = android.widget.ImageView(this).apply { scaleType = android.widget.ImageView.ScaleType.FIT_XY; visibility = View.GONE }
        val lidParams = WindowManager.LayoutParams(
            bounds.width(), bounds.height(), WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.START or Gravity.TOP; x = 0; y = 0 }
        runCatching { getSystemService(WindowManager::class.java).addView(lid, lidParams); cover = lid }
        adorn(adornWanted)
        // the home screen may have been up before this service was: have it send the strip's picture now,
        // rather than leave Android's window buttons showing until something happens to redraw
        MainActivity.current?.let { home -> home.runOnUiThread { home.onShellReady() } }
        try { getSystemService(WindowManager::class.java).addView(box, params); pill = box}
        catch (problem: Throwable) { android.util.Log.e("Shell", "control could not be added", problem) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // Android's own layers come and go over every app; they must not flip the control
        if (pkg == "com.android.systemui" || pkg == "android") return
        // the keyboard coming up is not another app in front: over this home screen's own search or settings
        // it must not bring the floating Home and Back out on top of the keys
        if (pkg == android.provider.Settings.Secure.getString(contentResolver, android.provider.Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')) return
        // this control appearing is itself reported as a window of this app; only the home screen
        // proper counts as "the launcher is in front"
        val screen = event.className?.toString().orEmpty()
        if (pkg == packageName && !screen.endsWith("MainActivity")) return
        // an app shown in a window inside the home screen has the rail beside it, so needs no control
        // keyboards and the like appear over a framed app without replacing it
        if (framed != null && adorned && !isApp(pkg)) return
        // Only the map belongs in a window. Any other app that turns up in one (Android does this to apps
        // opened from inside the map, and then remembers it) is handed to the home screen to be put right.
        if (pkg != packageName && pkg != framed && isApp(pkg)) pill?.postDelayed({
            val at = boundsOf(pkg) ?: return@postDelayed
            val screen = resources.displayMetrics
            if (com.ct200h.launcher.launch.windowed(at, screen.widthPixels, screen.heightPixels)) MainActivity.current?.fixWindowed(pkg)
        }, 700)
        pill?.visibility = if (pkg == packageName || pkg == framed) View.GONE else View.VISIBLE

    }

    /** Whether a package is something the driver opens, as opposed to a keyboard or a system layer. */
    private fun isApp(pkg: String): Boolean = packageManager.getLaunchIntentForPackage(pkg) != null

    @Volatile private var adorned = false

    /**
     * Shows or hides the rounded corners and the touch panes round the frame. The home screen keeps
     * them on for as long as its map belongs on screen, so they are already there when the framed
     * app arrives and still there until it has gone. Over the home screen's own card they change nothing.
     */
    fun adorn(on: Boolean) {
        adorned = on
        val v = if (on) View.VISIBLE else View.GONE
        corners?.visibility = v
        strip?.let { it.visibility = if (on && it.drawable != null) View.VISIBLE else View.GONE }
        catchers.forEach { it.visibility = v }
        if (on) pill?.visibility = View.GONE
    }

    /**
     * Where the framed app's window really is on the screen, or null if that cannot be told. Only the
     * list of windows and which app each belongs to is looked at, never what an app is showing.
     */
    fun framedBounds(): com.ct200h.launcher.launch.Frame? = boundsOf(framed)

    /** Where [pkg]'s window is on the screen, or null if it has none or that cannot be told. */
    fun boundsOf(pkg: String?): com.ct200h.launcher.launch.Frame? = runCatching {
        if (pkg == null) return null
        val window = windows.firstOrNull { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION && it.root?.packageName?.toString() == pkg } ?: return null
        val at = android.graphics.Rect().also(window::getBoundsInScreen)
        com.ct200h.launcher.launch.Frame(at.left, at.top, at.right, at.bottom)
    }.getOrNull()

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        pill?.let { runCatching { getSystemService(WindowManager::class.java).removeView(it) } }
        pill = null
        if (instance === this) instance = null
        corners?.let { runCatching { getSystemService(WindowManager::class.java).removeView(it) } }
        corners = null
        catchers.forEach { v -> runCatching { getSystemService(WindowManager::class.java).removeView(v) } }
        catchers.clear()
        strip?.let { v -> runCatching { getSystemService(WindowManager::class.java).removeView(v) } }
        strip = null
        cover?.let { v -> runCatching { getSystemService(WindowManager::class.java).removeView(v) } }
        cover = null
        super.onDestroy()
    }

    private fun goHome() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
    }

    /**
     * Fills everything outside a rounded rectangle with the home screen's black. With [fill] set,
     * also fills the inside with that colour, making a plain card.
     */
    private class Corners(context: Context, private val radius: Float, private val fill: Int? = null) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF000000.toInt() }

        // Only the four corners hold anything. The rest of this sheet is declared clear, so the map under
        // it reaches the glass without being blended through a full-size layer on every frame.
        override fun onAttachedToWindow() { super.onAttachedToWindow(); if (fill == null) parent?.requestTransparentRegion(this) }
        override fun gatherTransparentRegion(region: android.graphics.Region?): Boolean {
            if (region == null || fill != null) return super.gatherTransparentRegion(region)
            val r = kotlin.math.ceil(radius).toInt()
            val at = IntArray(2); getLocationInWindow(at)
            for ((x, y) in listOf(0 to 0, width - r to 0, 0 to height - r, width - r to height - r)) {
                region.op(at[0] + x, at[1] + y, at[0] + x + r, at[1] + y + r, android.graphics.Region.Op.DIFFERENCE)
            }
            return true
        }
        override fun onDraw(canvas: Canvas) {
            val p = Path().apply {
                fillType = Path.FillType.EVEN_ODD
                addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
                addRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, Path.Direction.CW)
            }
            canvas.drawPath(p, paint)
            if (fill != null) canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })
        }
    }

    /** A thin white line drawing of a house or a back arrow, matching the home screen's icons. */
    private class Glyph(context: Context, private val home: Boolean) : View(context) {
        private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; color = 0xFFECEEF1.toInt(); strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        override fun onDraw(canvas: Canvas) {
            val s = width / 24f * 0.5f                      // the drawing is on a 24 grid, at half the button's size
            pen.strokeWidth = 1.7f * s
            canvas.translate(width / 2f - 12f * s, height / 2f - 12f * s)
            val p = Path()
            if (home) {
                p.moveTo(4f * s, 11f * s); p.lineTo(12f * s, 4f * s); p.lineTo(20f * s, 11f * s)
                p.moveTo(6.5f * s, 9.5f * s); p.lineTo(6.5f * s, 19.5f * s); p.lineTo(17.5f * s, 19.5f * s); p.lineTo(17.5f * s, 9.5f * s)
            } else {
                p.moveTo(14.5f * s, 5f * s); p.lineTo(7.5f * s, 12f * s); p.lineTo(14.5f * s, 19f * s)
            }
            canvas.drawPath(p, pen)
        }
    }
}
