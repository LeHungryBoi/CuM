package com.lehungryboi.cum.hook

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.view.InputEvent
import android.view.MotionEvent
import com.lehungryboi.cum.PocContract
import com.lehungryboi.cum.gesture.EdgeSwipeRecognizer
import android.util.Log
import io.github.libxposed.api.XposedModule

/**
 * Runs only in system_server via Vector's onSystemServerStarting() lifecycle callback.
 *
 * POC contract: observe configured edge swipes and leave Android's original event stream untouched.
 */
internal object SystemServerRuntime {
    private const val TAG = "CuM"

    @Volatile private var xposedModule: XposedModule? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private val recognizer = EdgeSwipeRecognizer(
        edgeWidthPx = 24f,
        minimumDistancePx = 72f,
        enabledEdges = setOf(EdgeSwipeRecognizer.Edge.RIGHT)
    )

    @Volatile private var enabled = false
    @Volatile private var hookReady = false
    @Volatile private var leftEdgeEnabled = false
    @Volatile private var rightEdgeEnabled = true
    @Volatile private var lastEvent = "No input event received yet."
    @Volatile private var lastError = ""
    @Volatile private var inputHookError = ""

    private data class TouchStart(
        val edge: EdgeSwipeRecognizer.Edge?,
        val edgeWasEnabled: Boolean,
        val x: Float,
        val y: Float,
        val timeMs: Long
    )

    private var touchStart: TouchStart? = null
    private var motionDownCount = 0L
    private var systemContext: Context? = null
    private var inputManagerService: Any? = null
    private var inputFilterBridge: InputFilterBridge? = null
    private var overlayController: PocOverlayController? = null
    private var commandReceiverRegistered = false

    private val commandReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!isAllowedAppSender(this)) {
                log("Ignored command from an untrusted UID.")
                return
            }

            when (intent.action) {
                PocContract.ACTION_SET_ENABLED -> {
                    updateEdgeConfiguration(intent)
                    setEnabled(intent.getBooleanExtra(PocContract.EXTRA_ENABLED, false))
                }
                PocContract.ACTION_CONFIGURE_EDGES -> updateEdgeConfiguration(intent)
                PocContract.ACTION_SHOW_TEST_AREA -> showTestArea()
                PocContract.ACTION_STATUS_REQUEST -> sendStatus()
            }
        }
    }

    fun install(module: XposedModule, classLoader: ClassLoader) {
        xposedModule = module
        try {
            val serviceClass = classLoader.loadClass("com.android.server.input.InputManagerService")

            val filterMethod = serviceClass.declaredMethods
                .filter { method ->
                    method.name == "filterInputEvent" &&
                        method.parameterTypes.isNotEmpty() &&
                        InputEvent::class.java.isAssignableFrom(method.parameterTypes[0])
                }
                .maxByOrNull { it.parameterTypes.size }

            if (filterMethod == null) {
                // Keep installing the start() hook so the app can still report a useful
                // diagnostic instead of remaining on the generic "waiting" screen forever.
                inputHookError = "InputManagerService.filterInputEvent was not found; input events cannot be observed on this ROM."
                log(inputHookError)
            } else {
                try {
                    module.hook(filterMethod).intercept { chain ->
                        if (enabled) {
                            val event = chain.args.firstOrNull() as? MotionEvent
                            if (event != null) {
                                runCatching { observeMotionEvent(event) }
                                    .onFailure { logError("Input event observer failed", it) }
                            }
                        }
                        chain.proceed()
                    }
                    inputHookError = ""
                    log("Hooked InputManagerService.filterInputEvent.")
                } catch (error: Throwable) {
                    inputHookError = "Could not hook InputManagerService.filterInputEvent: ${error.message}"
                    log(inputHookError)
                    logError("InputManagerService.filterInputEvent hook registration failed", error)
                }
            }

            val startMethod = serviceClass.declaredMethods.firstOrNull {
                it.name == "start" && it.parameterTypes.isEmpty()
            }
            if (startMethod == null) {
                lastError = "InputManagerService.start() was not found."
                log(lastError)
                return
            }

            module.hook(startMethod).intercept { chain ->
                val result = chain.proceed()
                val service = chain.thisObject
                    ?: throw IllegalStateException("InputManagerService.start() had no receiver.")
                attachSystemServer(service, classLoader)
                result
            }

            val setInputFilter = serviceClass.declaredMethods.firstOrNull {
                it.name == "setInputFilter" && it.parameterTypes.size == 1
            }
            if (setInputFilter != null) {
                module.hook(setInputFilter).intercept { chain ->
                    val result = chain.proceed()
                    if (enabled && chain.args.firstOrNull() == null) {
                        mainHandler.post {
                            runCatching {
                                inputFilterBridge?.ensureInstalled(inputManagerService ?: return@runCatching)
                            }.onFailure {
                                lastError = "Input filter was removed and could not be restored: ${it.message}"
                                log(lastError)
                                setEnabled(false)
                            }
                        }
                    }
                    result
                }
            }

            log("System-framework hooks installed; waiting for InputManagerService.start().")
        } catch (error: Throwable) {
            lastError = "Hook installation failed: ${error.message}"
            log(lastError)
        }
    }

    private fun attachSystemServer(service: Any, classLoader: ClassLoader) {
        try {
            val context = SystemServerReflection.getObjectField(service, "mContext") as Context
            inputManagerService = service
            systemContext = context
            inputFilterBridge = InputFilterBridge(classLoader, ::log)
            overlayController = PocOverlayController(context, {
                setEnabled(false)
            }, ::log)

            registerCommandReceiver(context)
            hookReady = true
            lastError = inputHookError
            sendStatus()
            if (inputHookError.isBlank()) {
                log("InputManagerService is ready. POC remains disarmed until enabled from CuM.")
            } else {
                log("System server is attached, but gesture observation is unavailable: $inputHookError")
            }
        } catch (error: Throwable) {
            hookReady = false
            lastError = "Could not attach to InputManagerService: ${error.message}"
            log(lastError)
        }
    }

    private fun registerCommandReceiver(context: Context) {
        if (commandReceiverRegistered) return

        val filter = IntentFilter().apply {
            addAction(PocContract.ACTION_SET_ENABLED)
            addAction(PocContract.ACTION_CONFIGURE_EDGES)
            addAction(PocContract.ACTION_SHOW_TEST_AREA)
            addAction(PocContract.ACTION_STATUS_REQUEST)
        }

        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(commandReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(commandReceiver, filter)
        }
        commandReceiverRegistered = true
    }

    @Synchronized
    private fun updateEdgeConfiguration(intent: Intent) {
        leftEdgeEnabled = intent.getBooleanExtra(PocContract.EXTRA_LEFT_EDGE_ENABLED, false)
        rightEdgeEnabled = intent.getBooleanExtra(PocContract.EXTRA_RIGHT_EDGE_ENABLED, true)
        val edges = buildSet {
            if (leftEdgeEnabled) add(EdgeSwipeRecognizer.Edge.LEFT)
            if (rightEdgeEnabled) add(EdgeSwipeRecognizer.Edge.RIGHT)
        }
        recognizer.updateEnabledEdges(edges)

        val configured = describeEnabledEdges()
        lastEvent = "Configured active edges: $configured"
        overlayController?.updateTestArea(lastEvent)
        if (enabled && edges.isEmpty()) {
            setEnabled(false)
        } else {
            sendStatus()
        }
    }

    @Synchronized
    private fun setEnabled(requested: Boolean) {
        val context = systemContext
        val service = inputManagerService

        if (!requested) {
            enabled = false
            recognizer.reset()
            touchStart = null
            overlayController?.hide()
            overlayController?.updateTestArea("Observer is OFF. Select an edge and enable it in the CuM app.")
            if (service != null) {
                inputFilterBridge?.removeIfOwned(service)
            }
            lastError = inputHookError
            lastEvent = "POC disabled"
            sendStatus()
            log("POC disabled.")
            return
        }

        if (!hookReady || context == null || service == null) {
            lastError = "The system-server hook is not ready. Enable the System Framework / system scope in Vector and reboot."
            sendStatus()
            return
        }

        if (inputHookError.isNotBlank()) {
            lastError = inputHookError
            sendStatus()
            return
        }

        if (!leftEdgeEnabled && !rightEdgeEnabled) {
            lastError = "Select the left edge, right edge, or both before enabling the observer."
            sendStatus()
            return
        }

        // Show the emergency stop control BEFORE activating the input filter.
        val overlayAvailable = overlayController?.show() == true
        if (!overlayAvailable) {
            lastError = "Emergency stop overlay could not be displayed; input observation was not enabled."
            enabled = false
            sendStatus()
            return
        }

        try {
            val detail = inputFilterBridge?.ensureInstalled(service)
                ?: throw IllegalStateException("Input-filter bridge is unavailable.")
            enabled = true
            lastError = ""
            lastEvent = "Observer armed. Active edges: ${describeEnabledEdges()}."
            overlayController?.updateTestArea(lastEvent)
            log("POC armed. $detail")
        } catch (error: Throwable) {
            enabled = false
            overlayController?.hide()
            lastError = "Could not activate the input observer: ${error.message}"
            log(lastError)
        }
        sendStatus()
    }

    private fun showTestArea() {
        val message = buildString {
            append("Observer: ")
            append(if (enabled) "ON" else "OFF")
            append("\nActive edges: ")
            append(describeEnabledEdges())
            append("\n\nTap anywhere outside this card to try a touch. Swipe inward from a selected edge.")
            append("\n\nAndroid Back still works normally in this observer-only test.")
            append("\n\nNo input sample received yet.")
        }
        val shown = overlayController?.showTestArea(message) == true
        lastEvent = if (shown) {
            "Center gesture test area opened."
        } else {
            lastError = "The center gesture test area could not be displayed."
            lastError
        }
        sendStatus()
    }

    private fun observeMotionEvent(event: MotionEvent) {
        val context = systemContext ?: return
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val screenWidth = context.resources.displayMetrics.widthPixels.toFloat()
        val edgeWidthPx = 24f * density
        val minimumDistancePx = 72f * density
        recognizer.updateThresholds(edgeWidthPx, minimumDistancePx)

        val action = when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> EdgeSwipeRecognizer.Action.DOWN
            MotionEvent.ACTION_MOVE -> EdgeSwipeRecognizer.Action.MOVE
            MotionEvent.ACTION_UP -> EdgeSwipeRecognizer.Action.UP
            MotionEvent.ACTION_CANCEL -> EdgeSwipeRecognizer.Action.CANCEL
            else -> EdgeSwipeRecognizer.Action.OTHER
        }

        val x = event.rawX
        val y = event.rawY
        val edgeAtDown = if (action == EdgeSwipeRecognizer.Action.DOWN) {
            recognizer.edgeAt(x, screenWidth)
        } else {
            null
        }

        if (action == EdgeSwipeRecognizer.Action.DOWN) {
            motionDownCount += 1
            val edgeEnabled = edgeAtDown?.let(recognizer::isEnabled) == true
            touchStart = TouchStart(edgeAtDown, edgeEnabled, x, y, event.eventTime)
            lastEvent = if (edgeAtDown != null) {
                "${edgeAtDown.name} edge touch received at x=${x.toInt()} (${if (edgeEnabled) "enabled" else "disabled"})."
            } else {
                "Input path alive: touch #$motionDownCount at x=${x.toInt()}, y=${y.toInt()}."
            }
            overlayController?.updateTestArea(lastEvent)
            sendStatus()
        }

        val detectedEdge = recognizer.onEvent(
            action = action,
            x = x,
            y = y,
            eventTimeMs = event.eventTime,
            screenWidthPx = screenWidth,
            pointerCount = event.pointerCount
        )

        if (detectedEdge != null) {
            touchStart = null
            lastEvent = "${detectedEdge.name} edge swipe detected. Original Android navigation event passed through."
            overlayController?.showDetectedGesture(detectedEdge.name)
            sendStatus()
            log(lastEvent)
            return
        }

        if (action == EdgeSwipeRecognizer.Action.UP) {
            val start = touchStart
            if (start?.edge != null) {
                val deltaX = x - start.x
                val deltaY = y - start.y
                val duration = event.eventTime - start.timeMs
                lastEvent = if (start.edgeWasEnabled) {
                    "${start.edge.name} edge touch ended without a match: dx=${deltaX.toInt()}, dy=${deltaY.toInt()}, ${duration}ms."
                } else {
                    "${start.edge.name} edge was touched, but that edge is disabled."
                }
                overlayController?.updateTestArea(lastEvent)
                sendStatus()
            }
            touchStart = null
        } else if (action == EdgeSwipeRecognizer.Action.CANCEL) {
            if (touchStart?.edge != null) {
                lastEvent = "System cancelled the edge-touch sequence before a completed swipe."
                overlayController?.updateTestArea(lastEvent)
                sendStatus()
            }
            touchStart = null
        }
    }

    private fun describeEnabledEdges(): String = buildList {
        if (leftEdgeEnabled) add("LEFT")
        if (rightEdgeEnabled) add("RIGHT")
    }.joinToString(" + ").ifBlank { "none" }

    private fun isAllowedAppSender(receiver: BroadcastReceiver): Boolean {
        val context = systemContext ?: return false
        if (Build.VERSION.SDK_INT < 34) return false
        val senderUid = receiver.sentFromUid
        if (senderUid == Process.INVALID_UID || senderUid == Process.SYSTEM_UID) return false

        val expectedUid = runCatching {
            context.packageManager.getPackageUid(PocContract.APP_PACKAGE, 0)
        }.getOrNull() ?: return false
        return senderUid == expectedUid
    }

    private fun sendStatus() {
        val context = systemContext ?: return
        runCatching {
            val response = Intent(PocContract.ACTION_STATUS_RESPONSE)
                .setPackage(PocContract.APP_PACKAGE)
                .putExtra(PocContract.EXTRA_HOOK_READY, hookReady)
                .putExtra(PocContract.EXTRA_ENABLED, enabled)
                .putExtra(PocContract.EXTRA_LEFT_EDGE_ENABLED, leftEdgeEnabled)
                .putExtra(PocContract.EXTRA_RIGHT_EDGE_ENABLED, rightEdgeEnabled)
                .putExtra(PocContract.EXTRA_LAST_EVENT, lastEvent)
                .putExtra(PocContract.EXTRA_ERROR, lastError)
            context.sendBroadcast(response)
        }.onFailure {
            log("Status broadcast failed: ${it.message}")
        }
    }

    private fun log(message: String) {
        val module = xposedModule
        if (module != null) module.log(Log.INFO, TAG, message) else Log.i(TAG, message)
    }

    private fun logError(message: String, error: Throwable) {
        val module = xposedModule
        if (module != null) module.log(Log.ERROR, TAG, message, error) else Log.e(TAG, message, error)
    }
}
