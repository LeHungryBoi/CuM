package com.example.xposed

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.Resources
import android.hardware.input.InputManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import com.example.core.bridge.SystemGestureAction
import com.example.core.bridge.SystemHookSettings
import com.example.core.bridge.VectorBridgeContract
import com.example.core.bridge.VectorSelfHookProbe
import io.github.libxposed.api.XposedInterface.ExceptionMode
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam
import kotlin.math.abs

class CumXposedModule : XposedModule() {

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        super.onModuleLoaded(param)
        log(Log.INFO, TAG, "CuM module loaded in process=${param.processName} framework=$frameworkName api=$apiVersion")
    }

    override fun onSystemServerStarting(param: SystemServerStartingParam) {
        super.onSystemServerStarting(param)
        log(Log.INFO, TAG, "CuM system_server starting framework=$frameworkName api=$apiVersion")
        moduleRef = this
        ensureWorkerHandler()
        registerPrefsListener(this)

        val cl = param.classLoader
        installPermissionProbeHooks(cl)
        val inputOk = installPointerDispatcherHook(cl)
        inputHookInstalled = inputOk
        installPilferSuppressionHook(cl)

        log(Log.INFO, TAG, "CuM system_server hooks ready (inputHook=$inputOk)")
    }

    override fun onPackageReady(param: PackageReadyParam) {
        super.onPackageReady(param)
        log(Log.INFO, TAG, "CuM package ready: ${param.packageName} first=${param.isFirstPackage}")
        if (!param.isFirstPackage) return

        when (param.packageName) {
            VectorBridgeContract.APP_PACKAGE -> installSelfHookProbe(param.classLoader)
            "com.android.systemui" -> {
                moduleRef = this
                ensureWorkerHandler()
                registerPrefsListener(this)
                installSystemUiEdgeSuppression(param.classLoader)
            }
        }
    }

    private fun installSelfHookProbe(classLoader: ClassLoader) {
        runCatching {
            val probeCls = classLoader.loadClass(VectorSelfHookProbe::class.java.name)
            val method = probeCls.getDeclaredMethod("isModuleHooked")
            hook(method)
                .setExceptionMode(ExceptionMode.PROTECTIVE)
                .intercept { true }
            log(Log.INFO, TAG, "CuM self-hook probe installed")
        }.onFailure { err ->
            log(Log.ERROR, TAG, "Failed to install self-hook probe", err)
        }
    }

    private fun installPermissionProbeHooks(classLoader: ClassLoader) {
        val candidateClasses = listOf(
            "com.android.server.pm.permission.PermissionManagerServiceImpl",
            "com.android.server.pm.permission.PermissionManagerService",
            "com.android.server.pm.PackageManagerService"
        )
        var hookedCount = 0
        for (clsName in candidateClasses) {
            val cls = runCatching { classLoader.loadClass(clsName) }.getOrNull() ?: continue
            for (method in cls.declaredMethods) {
                if (method.name == "checkPermission" && method.returnType == Int::class.javaPrimitiveType) {
                    val params = method.parameterTypes
                    if (params.size >= 2 && params[0] == String::class.java && params[1] == String::class.java) {
                        runCatching {
                            hook(method)
                                .setExceptionMode(ExceptionMode.PROTECTIVE)
                                .intercept { chain ->
                                    val permName = chain.getArg(0) as? String
                                    val pkgName = chain.getArg(1) as? String
                                    if (pkgName == VectorBridgeContract.APP_PACKAGE &&
                                        permName != null &&
                                        permName.startsWith(VectorBridgeContract.APP_PACKAGE)
                                    ) {
                                        val handled = handleProbePermission(permName)
                                        if (handled != null) {
                                            return@intercept handled
                                        }
                                    }
                                    chain.proceed()
                                }
                            hookedCount++
                        }
                    }
                }
            }
        }
        log(Log.INFO, TAG, "CuM permission verification hooks installed: $hookedCount")
    }

    private fun handleProbePermission(permName: String): Int? {
        return when (permName) {
            VectorBridgeContract.PROBE_SYSTEM_SERVER -> PackageManager.PERMISSION_GRANTED
            VectorBridgeContract.PROBE_INPUT_HOOK -> {
                if (inputHookInstalled) PackageManager.PERMISSION_GRANTED
                else PackageManager.PERMISSION_DENIED
            }
            VectorBridgeContract.PROBE_REMOTE_PREFS_READY -> {
                if (remotePrefsReady) PackageManager.PERMISSION_GRANTED
                else PackageManager.PERMISSION_DENIED
            }
            VectorBridgeContract.EXEC_SYSTEM_BACK -> {
                if (dispatchSystemActionAsync(SystemGestureAction.SYSTEM_BACK, "VectorVerifyTest"))
                    PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED
            }
            VectorBridgeContract.EXEC_SYSTEM_HOME -> {
                if (dispatchSystemActionAsync(SystemGestureAction.SYSTEM_HOME, "VectorVerifyTest"))
                    PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED
            }
            VectorBridgeContract.EXEC_SYSTEM_RECENTS -> {
                if (dispatchSystemActionAsync(SystemGestureAction.SYSTEM_RECENTS, "VectorVerifyTest"))
                    PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED
            }
            else -> null
        }
    }

    private fun installPointerDispatcherHook(classLoader: ClassLoader): Boolean {
        val dispatcherCls = listOf(
            "com.android.server.wm.PointerEventDispatcher",
            "com.android.server.input.PointerEventDispatcher"
        ).firstNotNullOfOrNull { name ->
            runCatching { classLoader.loadClass(name) }.getOrNull()
        } ?: run {
            log(Log.ERROR, TAG, "PointerEventDispatcher class not found in system_server")
            return false
        }

        val onInputMethod = dispatcherCls.declaredMethods.firstOrNull { method ->
            method.name == "onInputEvent" &&
                method.parameterTypes.size == 1 &&
                InputEvent::class.java.isAssignableFrom(method.parameterTypes[0])
        } ?: run {
            val names = dispatcherCls.declaredMethods.map { it.name }.distinct().sorted().joinToString()
            log(Log.ERROR, TAG, "No compatible PointerEventDispatcher.onInputEvent method; available methods=$names")
            return false
        }

        return runCatching {
            hook(onInputMethod)
                .setExceptionMode(ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val settings = currentSettings
                    if (settings.hookEnabled) {
                        val event = chain.getArg(0) as? MotionEvent
                        if (event != null) {
                            processMotionEvent(event, settings)
                        }
                    }
                    chain.proceed()
                }
            true
        }.onFailure { err ->
            log(Log.ERROR, TAG, "Failed hooking PointerEventDispatcher.onInputEvent", err)
        }.getOrDefault(false)
    }

    private fun installPilferSuppressionHook(classLoader: ClassLoader) {
        val candidates = listOf(
            "com.android.server.wm.InputMonitor",
            "com.android.server.input.InputManagerService"
        )
        for (clsName in candidates) {
            val cls = runCatching { classLoader.loadClass(clsName) }.getOrNull() ?: continue
            for (method in cls.declaredMethods) {
                if (method.name == "pilferPointers") {
                    runCatching {
                        hook(method)
                            .setExceptionMode(ExceptionMode.PROTECTIVE)
                            .intercept { chain ->
                                val settings = currentSettings
                                val zone = activeGestureZone
                                val suppress = settings.hookEnabled && zone != null && when (zone) {
                                    EdgeZone.LEFT, EdgeZone.RIGHT -> settings.disableNativeEdgeBack
                                    EdgeZone.BOTTOM -> settings.disableNativeBottomNav
                                }
                                if (suppress) null else chain.proceed()
                            }
                        log(Log.INFO, TAG, "Installed pilferPointers hook on $clsName")
                    }
                }
            }
        }
    }

    private fun installSystemUiEdgeSuppression(classLoader: ClassLoader) {
        val candidates = listOf(
            "com.android.systemui.navigationbar.gestural.EdgeBackGestureHandler",
            "com.android.systemui.statusbar.phone.EdgeBackGestureHandler"
        )
        var hookedAny = false
        val details = mutableListOf<String>()

        for (clsName in candidates) {
            val cls = runCatching { classLoader.loadClass(clsName) }.getOrNull() ?: continue
            for (method in cls.declaredMethods) {
                when (method.name) {
                    "isWithinTouchRegion", "isWithinInsets" -> {
                        if (method.returnType == Boolean::class.javaPrimitiveType) {
                            runCatching {
                                hook(method)
                                    .setExceptionMode(ExceptionMode.PROTECTIVE)
                                    .intercept { chain ->
                                        val settings = currentSettings
                                        if (settings.hookEnabled && settings.disableNativeEdgeBack) {
                                            false
                                        } else {
                                            chain.proceed()
                                        }
                                    }
                                hookedAny = true
                                details.add("${cls.simpleName}.${method.name}")
                            }
                        }
                    }
                    "onMotionEvent", "onInputEvent" -> {
                        if (method.parameterTypes.size == 1) {
                            runCatching {
                                hook(method)
                                    .setExceptionMode(ExceptionMode.PROTECTIVE)
                                    .intercept { chain ->
                                        val settings = currentSettings
                                        if (settings.hookEnabled && settings.disableNativeEdgeBack) {
                                            null
                                        } else {
                                            chain.proceed()
                                        }
                                    }
                                hookedAny = true
                                details.add("${cls.simpleName}.${method.name}")
                            }
                        }
                    }
                }
            }
        }

        systemUiHookInstalled = hookedAny
        val detailSummary = if (details.isEmpty()) {
            "EdgeBackGestureHandler methods not found on this ROM"
        } else {
            "Hooked: ${details.distinct().joinToString()}"
        }
        log(Log.INFO, TAG, "CuM SystemUI suppression: $detailSummary")

        registerSystemUiPingReceiverWithRetry(hookedAny, detailSummary, attempt = 0)
    }

    private fun registerSystemUiPingReceiverWithRetry(
        hookedAny: Boolean,
        detailSummary: String,
        attempt: Int
    ) {
        workerHandler?.postDelayed({
            val app = resolveProcessContext()
            if (app == null) {
                if (attempt < 6) {
                    registerSystemUiPingReceiverWithRetry(hookedAny, detailSummary, attempt + 1)
                }
                return@postDelayed
            }
            if (!systemUiReceiverRegistered) {
                val registration = runCatching {
                    val filter = IntentFilter(VectorBridgeContract.ACTION_PING_SYSTEMUI)
                    val receiver = object : BroadcastReceiver() {
                        override fun onReceive(context: Context?, intent: Intent?) {
                            sendSystemUiHeartbeat(app, hookedAny, detailSummary)
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
                    } else {
                        @Suppress("UnspecifiedRegisterReceiverFlag")
                        app.registerReceiver(receiver, filter)
                    }
                }
                if (registration.isSuccess) {
                    systemUiReceiverRegistered = true
                    log(Log.INFO, TAG, "SystemUI ping receiver registered")
                } else {
                    val error = registration.exceptionOrNull()
                    log(Log.WARN, TAG, "SystemUI ping receiver registration failed; retry scheduled", error)
                    if (attempt < 6) {
                        registerSystemUiPingReceiverWithRetry(hookedAny, detailSummary, attempt + 1)
                    } else {
                        log(Log.ERROR, TAG, "SystemUI ping receiver registration exhausted retries")
                    }
                    return@postDelayed
                }
            }
            sendSystemUiHeartbeat(app, hookedAny, detailSummary)
        }, if (attempt == 0) 1200L else 1000L)
    }

    private fun sendSystemUiHeartbeat(context: Context, hookedAny: Boolean, detailSummary: String) {
        runCatching {
            val intent = Intent(VectorBridgeContract.ACTION_SYSTEMUI_HEARTBEAT).apply {
                `package` = VectorBridgeContract.APP_PACKAGE
                putExtra(VectorBridgeContract.EXTRA_SYSTEMUI_HOOKED, hookedAny)
                val prefsDetail = if (remotePrefsReady) "SystemUI RemotePreferences ready" else "SystemUI RemotePreferences pending"
                putExtra(VectorBridgeContract.EXTRA_SYSTEMUI_DETAIL, "$detailSummary • $prefsDetail")
            }
            context.sendBroadcast(intent)
        }
    }

    private enum class EdgeZone { LEFT, RIGHT, BOTTOM }

    companion object {
        private const val TAG = "CuM-Vector"

        @Volatile
        private var moduleRef: CumXposedModule? = null

        @Volatile
        private var currentSettings: SystemHookSettings = SystemHookSettings()

        @Volatile
        private var inputHookInstalled = false

        @Volatile
        private var systemUiHookInstalled = false

        @Volatile
        private var remotePrefs: SharedPreferences? = null

        @Volatile
        private var remotePrefsReady = false

        @Volatile
        private var prefsListenerRegistered = false

        @Volatile
        private var remotePrefsRetryScheduled = false

        private val remotePrefsRetryLock = Any()
        private const val REMOTE_PREFS_RETRY_DELAY_MS = 5_000L

        @Volatile
        private var systemUiReceiverRegistered = false

        @Volatile
        private var activeGestureZone: EdgeZone? = null

        private var downX = 0f
        private var downY = 0f
        private var gestureCommitted = false

        private var workerThread: HandlerThread? = null
        private var workerHandler: Handler? = null

        private fun ensureWorkerHandler() {
            if (workerHandler != null) return
            val thread = HandlerThread("CuM-VectorBridge").apply { start() }
            workerThread = thread
            workerHandler = Handler(thread.looper)
        }

        private fun registerPrefsListener(module: CumXposedModule) {
            val prefs = runCatching {
                module.getRemotePreferences(VectorBridgeContract.BRIDGE_PREFS_NAME)
            }.onFailure { err ->
                remotePrefsReady = false
                currentSettings = currentSettings.copy(hookEnabled = false)
                module.log(Log.WARN, TAG, "RemotePreferences service is not ready; retry scheduled", err)
                scheduleRemotePrefsRetry(module)
            }.getOrNull() ?: return

            if (remotePrefs !== prefs) {
                remotePrefs = prefs
                remotePrefsReady = false
                currentSettings = currentSettings.copy(hookEnabled = false)
                prefsListenerRegistered = false
            }

            if (!prefsListenerRegistered) {
                val listenerRegistration = runCatching {
                    prefs.registerOnSharedPreferenceChangeListener { _, _ ->
                        syncSettings(module)
                    }
                }
                if (listenerRegistration.isFailure) {
                    module.log(Log.WARN, TAG, "Unable to register RemotePreferences listener; retry scheduled", listenerRegistration.exceptionOrNull())
                    scheduleRemotePrefsRetry(module)
                    return
                }
                prefsListenerRegistered = true
            }

            syncSettings(module)
        }

        private fun syncSettings(module: CumXposedModule) {
            val result = runCatching {
                val prefs: SharedPreferences = remotePrefs
                    ?: module.getRemotePreferences(VectorBridgeContract.BRIDGE_PREFS_NAME).also { remotePrefs = it }
                val ctx = resolveProcessContext()
                val currentBootCount = if (ctx != null) {
                    runCatching {
                        Settings.Global.getInt(ctx.contentResolver, Settings.Global.BOOT_COUNT, -1)
                    }.getOrDefault(-1)
                } else {
                    -1
                }
                val currentBootWallMs = (System.currentTimeMillis() - SystemClock.elapsedRealtime()).coerceAtLeast(1L)
                val rawHookEnabled = prefs.getBoolean(VectorBridgeContract.KEY_HOOK_ENABLED, false)
                val armedBootCount = prefs.getInt(VectorBridgeContract.KEY_ARMED_BOOT_COUNT, -1)
                val armedWallMs = prefs.getLong(VectorBridgeContract.KEY_ARMED_WALL_TIME_MS, 0L)
                val effectiveHookEnabled = if (ctx == null) {
                    // Fail closed during early system_server boot before Context is ready
                    false
                } else {
                    VectorBridgeContract.isSessionArmedForBoot(
                        hookEnabled = rawHookEnabled,
                        armedBootCount = armedBootCount,
                        currentBootCount = currentBootCount,
                        armedWallTimeMs = armedWallMs,
                        currentBootWallTimeMs = currentBootWallMs
                    )
                }
                currentSettings = SystemHookSettings(
                    hookEnabled = effectiveHookEnabled,
                    disableNativeEdgeBack = prefs.getBoolean(VectorBridgeContract.KEY_DISABLE_NATIVE_EDGE_BACK, true),
                    disableNativeBottomNav = prefs.getBoolean(VectorBridgeContract.KEY_DISABLE_NATIVE_BOTTOM_NAV, false),
                    edgeZoneDp = prefs.getFloat(VectorBridgeContract.KEY_EDGE_ZONE_DP, 26f),
                    bottomZoneDp = prefs.getFloat(VectorBridgeContract.KEY_BOTTOM_ZONE_DP, 28f),
                    swipeThresholdDp = prefs.getFloat(VectorBridgeContract.KEY_SWIPE_THRESHOLD_DP, 44f),
                    leftEdgeAction = parseAction(prefs.getString(VectorBridgeContract.KEY_LEFT_ACTION, null), SystemGestureAction.SYSTEM_BACK),
                    rightEdgeAction = parseAction(prefs.getString(VectorBridgeContract.KEY_RIGHT_ACTION, null), SystemGestureAction.SYSTEM_BACK),
                    bottomEdgeAction = parseAction(prefs.getString(VectorBridgeContract.KEY_BOTTOM_ACTION, null), SystemGestureAction.CUM_VERTICAL_RECENTS)
                )
            }

            if (result.isSuccess) {
                remotePrefsReady = true
            } else {
                remotePrefsReady = false
                currentSettings = currentSettings.copy(hookEnabled = false)
                module.log(Log.WARN, TAG, "RemotePreferences read failed; gesture interception forced off and retry scheduled", result.exceptionOrNull())
                scheduleRemotePrefsRetry(module)
            }
        }

        private fun scheduleRemotePrefsRetry(module: CumXposedModule) {
            val handler = workerHandler ?: return
            synchronized(remotePrefsRetryLock) {
                if (remotePrefsReady || remotePrefsRetryScheduled) return
                remotePrefsRetryScheduled = true
            }
            handler.postDelayed({
                synchronized(remotePrefsRetryLock) {
                    remotePrefsRetryScheduled = false
                }
                if (!remotePrefsReady) registerPrefsListener(module)
            }, REMOTE_PREFS_RETRY_DELAY_MS)
        }

        private fun parseAction(raw: String?, fallback: SystemGestureAction): SystemGestureAction {
            return SystemGestureAction.entries.firstOrNull { it.name == raw } ?: fallback
        }

        private fun processMotionEvent(event: MotionEvent, settings: SystemHookSettings) {
            val metrics = Resources.getSystem().displayMetrics
            val density = metrics.density.coerceAtLeast(1f)
            val screenWidth = metrics.widthPixels.toFloat()
            val screenHeight = metrics.heightPixels.toFloat()
            val edgePx = settings.edgeZoneDp * density
            val bottomPx = settings.bottomZoneDp * density
            val thresholdPx = settings.swipeThresholdDp * density

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val x = event.rawX
                    val y = event.rawY
                    gestureCommitted = false
                    downX = x
                    downY = y

                    activeGestureZone = when {
                        y >= screenHeight - bottomPx && settings.bottomEdgeAction != SystemGestureAction.NONE -> EdgeZone.BOTTOM
                        x <= edgePx && settings.leftEdgeAction != SystemGestureAction.NONE -> EdgeZone.LEFT
                        x >= screenWidth - edgePx && settings.rightEdgeAction != SystemGestureAction.NONE -> EdgeZone.RIGHT
                        else -> null
                    }

                    if (activeGestureZone != null) {
                        emitDiscreteBroadcast("GESTURE_STARTED", "SystemHook:${activeGestureZone!!.name}", 0f, "Edge down")
                    }
                }

                MotionEvent.ACTION_MOVE -> {
                    val zone = activeGestureZone ?: return
                    if (gestureCommitted) return
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    val distance = when (zone) {
                        EdgeZone.LEFT -> if (dx > 0f && abs(dx) > abs(dy) * 0.8f) dx else 0f
                        EdgeZone.RIGHT -> if (dx < 0f && abs(dx) > abs(dy) * 0.8f) -dx else 0f
                        EdgeZone.BOTTOM -> if (dy < 0f && abs(dy) > abs(dx) * 0.8f) -dy else 0f
                    }
                    if (distance >= thresholdPx) {
                        gestureCommitted = true
                        val action = when (zone) {
                            EdgeZone.LEFT -> settings.leftEdgeAction
                            EdgeZone.RIGHT -> settings.rightEdgeAction
                            EdgeZone.BOTTOM -> settings.bottomEdgeAction
                        }
                        emitDiscreteBroadcast(
                            "GESTURE_FINISHED",
                            "SystemHook:${zone.name}",
                            1f,
                            "Committed ${action.label}"
                        )
                        dispatchSystemActionAsync(action, "SystemHook:${zone.name}")
                    }
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val zone = activeGestureZone
                    if (zone != null && !gestureCommitted) {
                        emitDiscreteBroadcast("GESTURE_CANCELLED", "SystemHook:${zone.name}", 0f, "Released before threshold")
                    }
                    activeGestureZone = null
                    gestureCommitted = false
                }
            }
        }

        private fun resolveProcessContext(): Context? {
            return runCatching {
                val atCls = Class.forName("android.app.ActivityThread")
                val app = atCls.getMethod("currentApplication").invoke(null) as? Context
                if (app != null) return@runCatching app
                val currentThread = atCls.getMethod("currentActivityThread").invoke(null)
                atCls.getMethod("getSystemContext").invoke(currentThread) as? Context
            }.getOrNull()
        }

        private fun emitDiscreteBroadcast(type: String, source: String, progress: Float, detail: String) {
            ensureWorkerHandler()
            workerHandler?.post {
                runCatching {
                    val ctx: Context = resolveProcessContext() ?: return@runCatching
                    val intent = Intent(VectorBridgeContract.ACTION_GESTURE_EVENT).apply {
                        `package` = VectorBridgeContract.APP_PACKAGE
                        putExtra(VectorBridgeContract.EXTRA_EVENT_TYPE, type)
                        putExtra(VectorBridgeContract.EXTRA_SOURCE, source)
                        putExtra(VectorBridgeContract.EXTRA_PROGRESS, progress)
                        putExtra(VectorBridgeContract.EXTRA_DETAIL, detail)
                    }
                    ctx.sendBroadcast(intent)
                }
            }
        }

        private fun dispatchSystemActionAsync(action: SystemGestureAction, source: String): Boolean {
            if (action == SystemGestureAction.NONE) return false
            ensureWorkerHandler()
            val handler = workerHandler ?: return false
            handler.post {
                runCatching {
                    val ctx: Context = resolveProcessContext() ?: return@runCatching
                    when (action) {
                        SystemGestureAction.SYSTEM_BACK -> injectKeyClick(ctx, KeyEvent.KEYCODE_BACK)
                        SystemGestureAction.SYSTEM_HOME -> injectKeyClick(ctx, KeyEvent.KEYCODE_HOME)
                        SystemGestureAction.SYSTEM_RECENTS -> injectKeyClick(ctx, KeyEvent.KEYCODE_APP_SWITCH)
                        SystemGestureAction.CUM_VERTICAL_RECENTS -> {
                            val intent = Intent(VectorBridgeContract.ACTION_OPEN_CUM_RECENTS).apply {
                                `package` = VectorBridgeContract.APP_PACKAGE
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                            ctx.startActivity(intent)
                        }
                        SystemGestureAction.NONE -> Unit
                    }
                }.onFailure { err ->
                    moduleRef?.log(Log.ERROR, TAG, "Failed executing $action from $source", err)
                }
            }
            return true
        }

        private fun injectKeyClick(context: Context, keyCode: Int) {
            val now = SystemClock.uptimeMillis()
            val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager ?: return
            val injectMethod = inputManager.javaClass.getMethod(
                "injectInputEvent",
                InputEvent::class.java,
                Int::class.javaPrimitiveType
            )
            val down = KeyEvent(
                now,
                now,
                KeyEvent.ACTION_DOWN,
                keyCode,
                0,
                0,
                KeyCharacterMap.VIRTUAL_KEYBOARD,
                0,
                KeyEvent.FLAG_FROM_SYSTEM,
                InputDevice.SOURCE_KEYBOARD
            )
            val up = KeyEvent(
                now,
                now + 12,
                KeyEvent.ACTION_UP,
                keyCode,
                0,
                0,
                KeyCharacterMap.VIRTUAL_KEYBOARD,
                0,
                KeyEvent.FLAG_FROM_SYSTEM,
                InputDevice.SOURCE_KEYBOARD
            )
            val downAccepted = injectMethod.invoke(inputManager, down, 0) as? Boolean ?: false
            val upAccepted = injectMethod.invoke(inputManager, up, 0) as? Boolean ?: false
            if (!downAccepted || !upAccepted) {
                throw IllegalStateException("InputManager.injectInputEvent rejected key event: down=$downAccepted up=$upAccepted")
            }
        }
    }
}
