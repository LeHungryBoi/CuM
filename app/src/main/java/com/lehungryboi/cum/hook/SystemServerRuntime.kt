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
import com.lehungryboi.cum.gesture.RightEdgeSwipeRecognizer
import de.robv.android.xposed.BroadcastReceiver as XposedBroadcastReceiver
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Runs only inside Android's system_server process (the "android" LSPosed scope).
 *
 * POC contract: observe one right-edge swipe and leave the original event stream untouched.
 */
internal object SystemServerRuntime {
    private const val TAG = "CuM"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val recognizer = RightEdgeSwipeRecognizer(
        edgeWidthPx = 24f,
        minimumDistancePx = 72f
    )

    @Volatile private var enabled = false
    @Volatile private var hookReady = false
    @Volatile private var lastEvent = "No gesture detected yet"
    @Volatile private var lastError = ""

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
                    setEnabled(intent.getBooleanExtra(PocContract.EXTRA_ENABLED, false))
                }
                PocContract.ACTION_STATUS_REQUEST -> sendStatus()
            }
        }
    }

    fun install(loadPackageParam: XC_LoadPackage.LoadPackageParam) {
        try {
            val serviceClass = XposedHelpers.findClass(
                "com.android.server.input.InputManagerService",
                loadPackageParam.classLoader
            )

            val filterMethod = serviceClass.declaredMethods
                .filter { method ->
                    method.name == "filterInputEvent" &&
                        method.parameterTypes.isNotEmpty() &&
                        InputEvent::class.java.isAssignableFrom(method.parameterTypes[0])
                }
                .maxByOrNull { it.parameterTypes.size }

            if (filterMethod == null) {
                lastError = "InputManagerService.filterInputEvent was not found."
                log(lastError)
                return
            }

            XposedBridge.hookMethod(filterMethod, object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!enabled) return
                    val event = param.args.firstOrNull() as? MotionEvent ?: return
                    observeMotionEvent(event)
                    // Intentionally do not set param.result: Android receives the original event.
                }
            })

            val startMethod = serviceClass.declaredMethods.firstOrNull {
                it.name == "start" && it.parameterTypes.isEmpty()
            }
            if (startMethod == null) {
                lastError = "InputManagerService.start() was not found."
                log(lastError)
                return
            }

            XposedBridge.hookMethod(startMethod, object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    attachSystemServer(param.thisObject, loadPackageParam.classLoader)
                }
            })

            val setInputFilter = serviceClass.declaredMethods.firstOrNull {
                it.name == "setInputFilter" && it.parameterTypes.size == 1
            }
            if (setInputFilter != null) {
                XposedBridge.hookMethod(setInputFilter, object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (enabled && param.args.firstOrNull() == null) {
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
                    }
                })
            }

            log("System-framework hooks installed; waiting for InputManagerService.start().")
        } catch (error: Throwable) {
            lastError = "Hook installation failed: ${error.message}"
            log(lastError)
        }
    }

    private fun attachSystemServer(service: Any, classLoader: ClassLoader) {
        try {
            val context = XposedHelpers.getObjectField(service, "mContext") as Context
            inputManagerService = service
            systemContext = context
            inputFilterBridge = InputFilterBridge(classLoader, ::log)
            overlayController = PocOverlayController(context, {
                setEnabled(false)
            }, ::log)

            registerCommandReceiver(context)
            hookReady = true
            lastError = ""
            sendStatus()
            log("InputManagerService is ready. POC remains disarmed until enabled from CuM.")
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
    private fun setEnabled(requested: Boolean) {
        val context = systemContext
        val service = inputManagerService

        if (!requested) {
            enabled = false
            recognizer.reset()
            overlayController?.hide()
            if (service != null) {
                inputFilterBridge?.removeIfOwned(service)
            }
            lastError = ""
            lastEvent = "POC disabled"
            sendStatus()
            log("POC disabled.")
            return
        }

        if (!hookReady || context == null || service == null) {
            lastError = "The system-server hook is not ready. Enable the android scope and reboot."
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
            lastEvent = "Armed. Swipe inward from the right edge."
            log("POC armed. $detail")
        } catch (error: Throwable) {
            enabled = false
            overlayController?.hide()
            lastError = "Could not activate the input observer: ${error.message}"
            log(lastError)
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
            MotionEvent.ACTION_DOWN -> RightEdgeSwipeRecognizer.Action.DOWN
            MotionEvent.ACTION_MOVE -> RightEdgeSwipeRecognizer.Action.MOVE
            MotionEvent.ACTION_UP -> RightEdgeSwipeRecognizer.Action.UP
            MotionEvent.ACTION_CANCEL -> RightEdgeSwipeRecognizer.Action.CANCEL
            else -> RightEdgeSwipeRecognizer.Action.OTHER
        }

        val detected = recognizer.onEvent(
            action = action,
            x = event.rawX,
            y = event.rawY,
            eventTimeMs = event.eventTime,
            screenWidthPx = screenWidth,
            pointerCount = event.pointerCount
        )

        if (detected) {
            lastEvent = "Right-edge swipe detected; original gesture passed through."
            overlayController?.showDetectedGesture()
            sendStatus()
            log(lastEvent)
        }
    }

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
                .putExtra(PocContract.EXTRA_LAST_EVENT, lastEvent)
                .putExtra(PocContract.EXTRA_ERROR, lastError)
            context.sendBroadcast(response)
        }.onFailure {
            log("Status broadcast failed: ${it.message}")
        }
    }

    private fun log(message: String) {
        XposedBridge.log("$TAG: $message")
    }
}
