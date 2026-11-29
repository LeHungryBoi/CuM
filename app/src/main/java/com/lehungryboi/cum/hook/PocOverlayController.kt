package com.lehungryboi.cum.hook

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView

/**
 * A system_server-owned floating kill switch.
 *
 * Window type 2027 is TYPE_ACCESSIBILITY_MAGNIFICATION_OVERLAY. This is intentionally
 * created from system_server rather than requesting SYSTEM_ALERT_WINDOW from the app.
 */
internal class PocOverlayController(
    private val context: Context,
    private val onStop: () -> Unit,
    private val log: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

    private var pill: TextView? = null
    private var resetDetectedLabel: Runnable? = null

    fun show(): Boolean {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            log("Overlay creation must run on the main thread.")
            return false
        }
        if (pill != null) return true

        val manager = windowManager ?: run {
            log("WindowManager is unavailable in system_server.")
            return false
        }

        val density = context.resources.displayMetrics.density
        val view = TextView(context).apply {
            text = LABEL_ACTIVE
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(
                (14f * density).toInt(),
                (11f * density).toInt(),
                (14f * density).toInt(),
                (11f * density).toInt()
            )
            background = GradientDrawable().apply {
                setColor(Color.rgb(30, 41, 59))
                cornerRadius = 24f * density
                setStroke((1.5f * density).toInt(), Color.rgb(56, 189, 248))
            }
            elevation = 8f * density
            contentDescription = "CuM proof of concept active. Tap to stop gesture observation."
            isClickable = true
            isFocusable = false
            setOnClickListener { onStop() }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            SYSTEM_OVERLAY_TYPE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (16f * density).toInt()
            y = (76f * density).toInt()
            title = "CuM POC Emergency Stop"
        }

        return try {
            manager.addView(view, params)
            pill = view
            true
        } catch (error: Throwable) {
            log("Could not create the emergency stop overlay: ${error.message}")
            pill = null
            false
        }
    }

    fun showDetectedGesture() {
        mainHandler.post {
            val view = pill ?: return@post
            resetDetectedLabel?.let(mainHandler::removeCallbacks)
            view.text = LABEL_DETECTED
            view.contentDescription = "Right-edge swipe detected. Tap to stop CuM observation."
            val reset = Runnable {
                pill?.let {
                    it.text = LABEL_ACTIVE
                    it.contentDescription = "CuM proof of concept active. Tap to stop gesture observation."
                }
            }
            resetDetectedLabel = reset
            mainHandler.postDelayed(reset, DETECTED_LABEL_DURATION_MS)
        }
    }

    fun hide() {
        val remove = {
            resetDetectedLabel?.let(mainHandler::removeCallbacks)
            resetDetectedLabel = null
            pill?.let { view ->
                try {
                    windowManager?.removeViewImmediate(view)
                } catch (error: Throwable) {
                    log("Could not remove the emergency stop overlay: ${error.message}")
                }
            }
            pill = null
        }

        if (Looper.myLooper() == Looper.getMainLooper()) {
            remove()
        } else {
            mainHandler.post { remove() }
        }
    }

    companion object {
        private const val SYSTEM_OVERLAY_TYPE = 2027
        private const val DETECTED_LABEL_DURATION_MS = 1_500L
        private const val LABEL_ACTIVE = "CuM POC  •  ON  ·  STOP"
        private const val LABEL_DETECTED = "RIGHT EDGE SEEN  ·  STOP"
    }
}
