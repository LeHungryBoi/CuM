package com.example.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.example.CumApplication
import com.example.MainActivity
import com.example.R
import com.example.core.bridge.SystemGestureAction
import com.example.core.bridge.SystemHookSettings
import com.example.core.bridge.VectorBridgeContract
import com.example.core.bridge.VectorServiceStatus
import com.example.core.events.CumEventType
import com.example.core.events.GestureLabRepository
import com.example.core.recents.RecentTasksRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

class FloatingRescueService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private lateinit var rootContainer: FrameLayout
    private lateinit var windowParams: WindowManager.LayoutParams

    private val cumApp by lazy { application as CumApplication }
    private val recentsRepo by lazy { RecentTasksRepository(this) }
    private val gestureLabRepo by lazy { GestureLabRepository(this) }

    private var isExpanded = false
    private var currentSettings = SystemHookSettings()
    private var currentVectorStatus = VectorServiceStatus()
    private var quickApps: List<QuickAppEntry> = emptyList()

    private data class QuickAppEntry(
        val packageName: String,
        val label: String,
        val icon: Drawable?
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundNotification()
        _isRunning.value = true

        rootContainer = FrameLayout(this)
        val density = resources.displayMetrics.density
        val startX = resources.displayMetrics.widthPixels - (84 * density).toInt()
        val startY = (resources.displayMetrics.heightPixels * 0.35f).toInt()

        windowParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = startX.coerceAtLeast(dp(8))
            y = startY.coerceAtLeast(dp(48))
        }

        renderUi()
        runCatching { windowManager.addView(rootContainer, windowParams) }
            .onFailure {
                _isRunning.value = false
                stopSelf()
                return
            }

        serviceScope.launch {
            cumApp.vectorBridge.hookSettings.collect { settings ->
                currentSettings = settings
                renderUi()
            }
        }
        serviceScope.launch {
            cumApp.vectorBridge.status.collect { status ->
                currentVectorStatus = status
                renderUi()
            }
        }
        refreshQuickApps()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISABLE_HOOK -> {
                toggleSystemHook(forceDisable = true)
            }
            ACTION_STOP_OVERLAY -> {
                serviceScope.launch {
                    gestureLabRepo.updateConfig {
                        it.copy(
                            floatingOverlayEnabled = false,
                            overlayArmedBootCount = -1,
                            overlayArmedWallTimeMs = 0L
                        )
                    }
                    stopSelf()
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        _isRunning.value = false
        runCatching {
            if (::windowManager.isInitialized && ::rootContainer.isInitialized && rootContainer.isAttachedToWindow) {
                windowManager.removeViewImmediate(rootContainer)
            }
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Floating Rescue Button",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
            description = "Keeps the CuM emergency hook kill-switch and app swapper pill active."
        }
        nm?.createNotificationChannel(channel)

        val openLabIntent = Intent(this, MainActivity::class.java).apply {
            action = VectorBridgeContract.ACTION_OPEN_GESTURE_LAB
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val openLabPending = PendingIntent.getActivity(
            this,
            101,
            openLabIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disableHookIntent = Intent(this, FloatingRescueService::class.java).apply {
            action = ACTION_DISABLE_HOOK
        }
        val disableHookPending = PendingIntent.getService(
            this,
            102,
            disableHookIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hideIntent = Intent(this, FloatingRescueService::class.java).apply {
            action = ACTION_STOP_OVERLAY
        }
        val hidePending = PendingIntent.getService(
            this,
            103,
            hideIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("CuM Floating Rescue Active")
            .setContentText("Tap floating pill to swap apps or disable system gesture hook.")
            .setOngoing(true)
            .setContentIntent(openLabPending)
            .addAction(Notification.Action.Builder(null, "Disable Hook", disableHookPending).build())
            .addAction(Notification.Action.Builder(null, "Hide", hidePending).build())
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun refreshQuickApps() {
        serviceScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                recentsRepo.initialize()
                val pm = packageManager
                val recentPkgs = recentsRepo.sessions.value.map { it.packageName }.distinct()

                val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val allLaunchables = pm.queryIntentActivities(launchIntent, PackageManager.ResolveInfoFlags.of(0L))
                    .mapNotNull { it.activityInfo?.packageName }
                    .distinct()
                    .filter { it != packageName }

                val ordered = (recentPkgs + allLaunchables).distinct().take(6)
                ordered.mapNotNull { pkg ->
                    runCatching {
                        val appInfo = pm.getApplicationInfo(pkg, 0)
                        QuickAppEntry(
                            packageName = pkg,
                            label = pm.getApplicationLabel(appInfo).toString(),
                            icon = pm.getApplicationIcon(appInfo)
                        )
                    }.getOrNull()
                }
            }
            quickApps = loaded
            if (isExpanded) renderUi()
        }
    }

    private fun renderUi() {
        if (!::rootContainer.isInitialized) return
        rootContainer.removeAllViews()
        val view = if (isExpanded) buildExpandedMenu() else buildCollapsedPill()
        rootContainer.addView(view)
        clampWindowPosition()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildCollapsedPill(): View {
        val hookOn = currentSettings.hookEnabled
        val vectorReady = currentVectorStatus.systemServerHookActive

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(14), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#E6101727"))
                setStroke(
                    dp(1),
                    if (hookOn) Color.parseColor("#00E5FF") else Color.parseColor("#F59E0B")
                )
            }
            elevation = dp(8).toFloat()
        }

        val statusDot = View(this).apply {
            val size = dp(9)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = dp(8)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(
                    when {
                        hookOn && vectorReady -> Color.parseColor("#4ADE80")
                        hookOn -> Color.parseColor("#00E5FF")
                        else -> Color.parseColor("#F59E0B")
                    }
                )
            }
        }

        val label = TextView(this).apply {
            text = if (hookOn) "CuM ON" else "CuM OFF"
            textSize = 12f
            setTextColor(Color.WHITE)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

        pill.addView(statusDot)
        pill.addView(label)

        attachDragBehavior(pill)
        return pill
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildExpandedMenu(): View {
        val hookOn = currentSettings.hookEnabled
        val vectorReady = currentVectorStatus.systemServerHookActive

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(12))
            layoutParams = FrameLayout.LayoutParams(dp(276), FrameLayout.LayoutParams.WRAP_CONTENT)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(22).toFloat()
                setColor(Color.parseColor("#F20D1422"))
                setStroke(dp(1), Color.parseColor("#334155"))
            }
            elevation = dp(14).toFloat()
        }

        // Header (also draggable)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleText = TextView(this).apply {
            text = "CuM Floating Rescue"
            textSize = 14f
            setTextColor(Color.WHITE)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        val statusText = TextView(this).apply {
            text = buildString {
                append(if (hookOn) "Gesture Hook: ON" else "Gesture Hook: DISABLED")
                append(" • ")
                append(if (vectorReady) "Vector OK" else "Fallback Mode")
            }
            textSize = 11f
            setTextColor(
                if (hookOn) Color.parseColor("#7DD3FC") else Color.parseColor("#FBBF24")
            )
        }
        titleCol.addView(titleText)
        titleCol.addView(statusText)

        val closeBtn = createChipButton(
            text = "✕",
            bgHex = "#1E293B",
            fgHex = "#E2E8F0"
        ) {
            isExpanded = false
            renderUi()
            snapToNearestEdge()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
        }

        header.addView(titleCol)
        header.addView(closeBtn)
        attachDragBehavior(header, allowTapToCollapse = false)
        card.addView(header)

        // Primary Emergency Toggle Button
        val killSwitchBtn = createActionBannerButton(
            text = if (hookOn) "Disable System Hook (Restore Stock)" else "Re-enable System Gesture Hook",
            bgHex = if (hookOn) "#9F1239" else "#0E7490",
            fgHex = "#FFFFFF"
        ) {
            toggleSystemHook(forceDisable = false)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }
        card.addView(killSwitchBtn)

        // Navigation fallback row
        val navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }

        val navItems = listOf(
            "Back" to { triggerBackAction() },
            "Home" to { triggerHomeAction() },
            "Sys Rec" to { triggerSystemRecentsAction() },
            "CuM Rec" to { openCumRecents() }
        )
        navItems.forEachIndexed { idx, (label, action) ->
            val btn = createChipButton(
                text = label,
                bgHex = "#1E293B",
                fgHex = "#F8FAFC"
            ) { action() }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                    if (idx > 0) marginStart = dp(6)
                }
            }
            navRow.addView(btn)
        }
        card.addView(navRow)

        // Quick App Swapper Strip
        val swapHeader = TextView(this).apply {
            text = "Quick Swap App"
            textSize = 11f
            setTextColor(Color.parseColor("#94A3B8"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
                bottomMargin = dp(6)
            }
        }
        card.addView(swapHeader)

        if (quickApps.isEmpty()) {
            val emptyHint = TextView(this).apply {
                text = "Loading installed apps..."
                textSize = 11f
                setTextColor(Color.parseColor("#64748B"))
            }
            card.addView(emptyHint)
        } else {
            val scroll = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            val appsRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            quickApps.forEachIndexed { idx, appEntry ->
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                    layoutParams = LinearLayout.LayoutParams(dp(58), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        if (idx > 0) marginStart = dp(6)
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(12).toFloat()
                        setColor(Color.parseColor("#162033"))
                    }
                    setOnClickListener { swapToApp(appEntry.packageName, appEntry.label) }
                }
                val iconView = ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
                    appEntry.icon?.let { setImageDrawable(it) }
                }
                val nameView = TextView(this).apply {
                    text = appEntry.label
                    textSize = 10f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER
                    setTextColor(Color.parseColor("#E2E8F0"))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp(4)
                    }
                }
                tile.addView(iconView)
                tile.addView(nameView)
                appsRow.addView(tile)
            }
            scroll.addView(appsRow)
            card.addView(scroll)
        }

        // Footer links
        val footerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }
        val labBtn = createChipButton("Gesture Lab", "#172554", "#93C5FD") {
            openGestureLab()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
        }
        val hideBtn = createChipButton("Hide Overlay", "#1E293B", "#94A3B8") {
            serviceScope.launch {
                gestureLabRepo.updateConfig {
                    it.copy(
                        floatingOverlayEnabled = false,
                        overlayArmedBootCount = -1,
                        overlayArmedWallTimeMs = 0L
                    )
                }
                stopSelf()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                marginStart = dp(8)
            }
        }
        footerRow.addView(labBtn)
        footerRow.addView(hideBtn)
        card.addView(footerRow)

        return card
    }

    private fun toggleSystemHook(forceDisable: Boolean) {
        val nextEnabled = if (forceDisable) false else !currentSettings.hookEnabled
        cumApp.vectorBridge.updateHookSettings { it.copy(hookEnabled = nextEnabled) }
        val statusMsg = if (nextEnabled) {
            "CuM system gesture hook ENABLED"
        } else {
            "CuM system gesture hook DISABLED — stock gestures restored"
        }
        cumApp.eventBus.emit(
            type = if (nextEnabled) CumEventType.GESTURE_STARTED else CumEventType.GESTURE_CANCELLED,
            source = "FloatingRescue",
            detail = statusMsg
        )
        Toast.makeText(this, statusMsg, Toast.LENGTH_SHORT).show()
    }

    private fun triggerBackAction() {
        val res = cumApp.vectorBridge.executePrivilegedTest(SystemGestureAction.SYSTEM_BACK)
        res.onFailure {
            Toast.makeText(
                this,
                "Vector system_server hook inactive — tap 'Disable System Hook' or use CuM Recents.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun triggerHomeAction() {
        val res = cumApp.vectorBridge.executePrivilegedTest(SystemGestureAction.SYSTEM_HOME)
        if (res.isFailure) {
            val homeIntent = Intent(this, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            runCatching { startActivity(homeIntent) }
        }
        isExpanded = false
        renderUi()
        snapToNearestEdge()
    }

    private fun triggerSystemRecentsAction() {
        val res = cumApp.vectorBridge.executePrivilegedTest(SystemGestureAction.SYSTEM_RECENTS)
        if (res.isFailure) {
            Toast.makeText(
                this,
                "System Recents requires Vector hook active; opening CuM App Swapper.",
                Toast.LENGTH_SHORT
            ).show()
            openCumRecents()
        } else {
            isExpanded = false
            renderUi()
            snapToNearestEdge()
        }
    }

    private fun openCumRecents() {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = VectorBridgeContract.ACTION_OPEN_CUM_RECENTS
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        runCatching { startActivity(intent) }
        isExpanded = false
        renderUi()
        snapToNearestEdge()
    }

    private fun openGestureLab() {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = VectorBridgeContract.ACTION_OPEN_GESTURE_LAB
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        runCatching { startActivity(intent) }
        isExpanded = false
        renderUi()
        snapToNearestEdge()
    }

    private fun swapToApp(targetPkg: String, label: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(targetPkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        if (launchIntent != null) {
            runCatching { startActivity(launchIntent) }
                .onSuccess {
                    cumApp.eventBus.emit(
                        type = CumEventType.APP_TRANSITION_STARTED,
                        source = "FloatingSwapper",
                        packageName = targetPkg,
                        detail = "Swapped to $label"
                    )
                    isExpanded = false
                    renderUi()
                    snapToNearestEdge()
                }
                .onFailure {
                    Toast.makeText(this, "Unable to open $label", Toast.LENGTH_SHORT).show()
                }
        } else {
            Toast.makeText(this, "$label has no launcher activity", Toast.LENGTH_SHORT).show()
        }
    }

    private fun createActionBannerButton(
        text: String,
        bgHex: String,
        fgHex: String,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 12f
            gravity = Gravity.CENTER
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor(fgHex))
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor(bgHex))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun createChipButton(
        text: String,
        bgHex: String,
        fgHex: String,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 11f
            gravity = Gravity.CENTER
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor(fgHex))
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor(bgHex))
            }
            setOnClickListener { onClick() }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragBehavior(target: View, allowTapToCollapse: Boolean = true) {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var startWindowX = 0
        var startWindowY = 0
        var downRawX = 0f
        var downRawY = 0f
        var dragging = false

        target.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startWindowX = windowParams.x
                    startWindowY = windowParams.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        dragging = true
                    }
                    if (dragging) {
                        windowParams.x = startWindowX + dx.toInt()
                        windowParams.y = startWindowY + dy.toInt()
                        clampWindowPosition()
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragging && allowTapToCollapse) {
                        isExpanded = !isExpanded
                        if (isExpanded) refreshQuickApps()
                        renderUi()
                    } else if (dragging && !isExpanded) {
                        snapToNearestEdge()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun clampWindowPosition() {
        if (!::windowManager.isInitialized || !::rootContainer.isInitialized || !rootContainer.isAttachedToWindow) return
        val metrics = resources.displayMetrics
        val viewWidth = rootContainer.width.takeIf { it > 0 } ?: if (isExpanded) dp(276) else dp(96)
        val viewHeight = rootContainer.height.takeIf { it > 0 } ?: if (isExpanded) dp(280) else dp(44)
        val maxX = (metrics.widthPixels - viewWidth - dp(8)).coerceAtLeast(dp(8))
        val maxY = (metrics.heightPixels - viewHeight - dp(24)).coerceAtLeast(dp(32))
        windowParams.x = windowParams.x.coerceIn(dp(8), maxX)
        windowParams.y = windowParams.y.coerceIn(dp(32), maxY)
        runCatching { windowManager.updateViewLayout(rootContainer, windowParams) }
    }

    private fun snapToNearestEdge() {
        val metrics = resources.displayMetrics
        val viewWidth = rootContainer.width.takeIf { it > 0 } ?: dp(96)
        val midX = windowParams.x + viewWidth / 2
        windowParams.x = if (midX < metrics.widthPixels / 2) {
            dp(10)
        } else {
            (metrics.widthPixels - viewWidth - dp(10)).coerceAtLeast(dp(10))
        }
        clampWindowPosition()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val CHANNEL_ID = "cum_rescue_overlay"
        private const val NOTIFICATION_ID = 7701
        private const val ACTION_DISABLE_HOOK = "com.aistudio.cumlauncher.vkmqrx.OVERLAY_DISABLE_HOOK"
        private const val ACTION_STOP_OVERLAY = "com.aistudio.cumlauncher.vkmqrx.OVERLAY_STOP"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun hasOverlayPermission(context: Context): Boolean = Settings.canDrawOverlays(context)

        fun openOverlayPermissionSettings(context: Context) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }

        fun start(context: Context): Boolean {
            if (!hasOverlayPermission(context)) return false
            val intent = Intent(context, FloatingRescueService::class.java)
            context.startForegroundService(intent)
            return true
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingRescueService::class.java))
        }
    }
}
