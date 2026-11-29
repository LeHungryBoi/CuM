package com.lehungryboi.cum.hook

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

/**
 * System-server-owned POC UI: an emergency stop pill and a temporary center test panel.
 *
 * Both windows use the same privileged system overlay type. The center panel is deliberately
 * independent of the app Activity, so it remains visible if Android Back navigates away from it.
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
    private var testArea: TextView? = null
    private var resetDetectedLabel: Runnable? = null

    fun show(): Boolean {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            log("Emergency-stop overlay creation must run on the main thread.")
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
            background = roundedBackground(
                fill = Color.rgb(30, 41, 59),
                stroke = Color.rgb(56, 189, 248),
                density = density
            )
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

    /**
     * Opens a centered, tappable test card. It does not cover the screen, so edge gestures
     * remain available to Android's normal navigation pipeline.
     */
    fun showTestArea(initialMessage: String): Boolean {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            log("Test-area overlay creation must run on the main thread.")
            return false
        }
        testArea?.let {
            it.text = formatTestMessage(initialMessage)
            return true
        }

        val manager = windowManager ?: run {
            log("WindowManager is unavailable in system_server.")
            return false
        }
        val density = context.resources.displayMetrics.density
        val screenWidth = context.resources.displayMetrics.widthPixels
        val cardWidth = (screenWidth - 32f * density).toInt().coerceAtLeast((240f * density).toInt())

        val view = TextView(context).apply {
            text = formatTestMessage(initialMessage)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setLineSpacing(4f * density, 1f)
            setPadding(
                (24f * density).toInt(),
                (26f * density).toInt(),
                (24f * density).toInt(),
                (26f * density).toInt()
            )
            background = roundedBackground(
                fill = Color.rgb(15, 23, 42),
                stroke = Color.rgb(56, 189, 248),
                density = density
            )
            elevation = 18f * density
            isClickable = true
            isFocusable = false
            contentDescription = "CuM gesture test panel. Tap to close the test area."
            setOnClickListener { hideTestArea() }
        }

        val params = WindowManager.LayoutParams(
            cardWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            SYSTEM_OVERLAY_TYPE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            title = "CuM Gesture Test Area"
        }

        return try {
            manager.addView(view, params)
            testArea = view
            true
        } catch (error: Throwable) {
            log("Could not create the gesture test area: ${error.message}")
            testArea = null
            false
        }
    }

    fun updateTestArea(message: String) {
        mainHandler.post {
            testArea?.text = formatTestMessage(message)
        }
    }

    fun showDetectedGesture(edgeName: String) {
        mainHandler.post {
            val view = pill ?: return@post
            resetDetectedLabel?.let(mainHandler::removeCallbacks)
            view.text = "$edgeName EDGE SEEN  ·  STOP"
            view.contentDescription = "$edgeName edge swipe detected. Tap to stop CuM observation."

            val reset = Runnable {
                pill?.let {
                    it.text = LABEL_ACTIVE
                    it.contentDescription =
                        "CuM proof of concept active. Tap to stop gesture observation."
                }
            }
            resetDetectedLabel = reset
            mainHandler.postDelayed(reset, DETECTED_LABEL_DURATION_MS)
            updateTestArea("$edgeName EDGE SWIPE DETECTED\nAndroid Back is still passed through in this observer-only POC.")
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

    fun hideTestArea() {
        val remove = {
            testArea?.let { view ->
                try {
                    windowManager?.removeViewImmediate(view)
                } catch (error: Throwable) {
                    log("Could not remove the gesture test area: ${error.message}")
                }
            }
            testArea = null
        }

        if (Looper.myLooper() == Looper.getMainLooper()) {
            remove()
        } else {
            mainHandler.post { remove() }
        }
    }

    private fun formatTestMessage(message: String): String =
        "CuM · GESTURE TEST\n\n$message\n\nTap this card to close the test area"

    private fun roundedBackground(fill: Int, stroke: Int, density: Float) =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = 20f * density
            setStroke((1.5f * density).toInt(), stroke)
        }

    companion object {
        private const val SYSTEM_OVERLAY_TYPE = 2027
        private const val DETECTED_LABEL_DURATION_MS = 1_500L
        private const val LABEL_ACTIVE = "CuM POC  •  ON  ·  STOP"
    }
}
