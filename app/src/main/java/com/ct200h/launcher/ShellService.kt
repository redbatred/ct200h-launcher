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

    companion object {
        /** The app the home screen is showing inside its own frame, if any. */
        @Volatile var framed: String? = null
    }

    override fun onServiceConnected() {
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
        try { getSystemService(WindowManager::class.java).addView(box, params); pill = box}
        catch (problem: Throwable) { android.util.Log.e("Shell", "control could not be added", problem) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // Android's own layers come and go over every app; they must not flip the control
        if (pkg == "com.android.systemui" || pkg == "android") return
        // this control appearing is itself reported as a window of this app; only the home screen
        // proper counts as "the launcher is in front"
        val screen = event.className?.toString().orEmpty()
        if (pkg == packageName && !screen.endsWith("MainActivity")) return
        // an app shown in a window inside the home screen has the rail beside it, so needs no control
        pill?.visibility = if (pkg == packageName || pkg == framed) View.GONE else View.VISIBLE
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        pill?.let { runCatching { getSystemService(WindowManager::class.java).removeView(it) } }
        pill = null
        super.onDestroy()
    }

    private fun goHome() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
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
