package com.lehungryboi.cum.ui

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.lehungryboi.cum.BuildConfig
import com.lehungryboi.cum.PocContract

class MainActivity : Activity() {
    private lateinit var statusView: TextView
    private lateinit var lastEventView: TextView
    private lateinit var leftEdgeCheckBox: CheckBox
    private lateinit var rightEdgeCheckBox: CheckBox
    private lateinit var enableButton: Button
    private lateinit var disableButton: Button
    private lateinit var testAreaButton: Button
    private lateinit var retryConnectionButton: Button

    private val mainHandler = Handler(Looper.getMainLooper())
    private var statusRequestPending = false
    private val statusTimeoutRunnable = Runnable {
        statusRequestPending = false
        if (statusRequestPending && !hookReady) {
            statusView.text = "No status reply from CuM's system-server hook after ${STATUS_TIMEOUT_MS / 1000.0} seconds.\n\nThis does not prove LSPosed itself is disabled. Check that the LSPosed framework is active, CuM is enabled, and its scope includes System Framework. Then reboot and check LSPosed → Logs for CuM entries. See docs/LSPOSED.md."
            lastEventView.text = "No system-server status response reached the CuM app. The test controls remain disabled until this handshake succeeds."
        }
        refreshButtons()
    }

    private var receiverRegistered = false
    private var hookReady = false
    private var observerEnabled = false
    private var leftEdgeEnabled = false
    private var rightEdgeEnabled = true

    private val preferences by lazy {
        getSharedPreferences("gesture_observer_poc", Context.MODE_PRIVATE)
    }

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != PocContract.ACTION_STATUS_RESPONSE) return
            if (Build.VERSION.SDK_INT >= 34 && sentFromUid != Process.SYSTEM_UID) {
                statusView.text =
                    "A hook status reply arrived, but its sender UID was rejected: $sentFromUid (expected ${Process.SYSTEM_UID})."
                lastEventView.text = "The reply reached CuM, but failed system-server sender verification."
                mainHandler.removeCallbacks(statusTimeoutRunnable)
                statusRequestPending = false
                refreshButtons()
                return
            }

            mainHandler.removeCallbacks(statusTimeoutRunnable)
            statusRequestPending = false
            val wasHookReady = hookReady
            hookReady = intent.getBooleanExtra(PocContract.EXTRA_HOOK_READY, false)
            observerEnabled = intent.getBooleanExtra(PocContract.EXTRA_ENABLED, false)
            val error = intent.getStringExtra(PocContract.EXTRA_ERROR).orEmpty()
            val lastEvent = intent.getStringExtra(PocContract.EXTRA_LAST_EVENT).orEmpty()

            statusView.text = when {
                !hookReady -> "CuM replied, but the system-server hook is not ready. Check the LSPosed logs for the failure point."
                observerEnabled -> "Observer is ON · active edges: ${activeEdgesLabel()}."
                leftEdgeEnabled || rightEdgeEnabled -> "Hook loaded · observer is OFF."
                else -> "Hook loaded · choose at least one edge to enable the observer."
            }
            if (error.isNotBlank()) {
                statusView.text = "$error\n\n${statusView.text}"
            }
            lastEventView.text = lastEvent.ifBlank { "No input event received yet." }
            refreshButtons()

            // The system_server receiver may not exist yet when the Activity first resumes.
            // Re-send the saved edge selection once the hook reports readiness.
            if (hookReady && !wasHookReady) {
                applyEdgeConfiguration()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        leftEdgeEnabled = preferences.getBoolean(PREF_LEFT_EDGE, false)
        rightEdgeEnabled = preferences.getBoolean(PREF_RIGHT_EDGE, true)
        buildUi()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(PocContract.ACTION_STATUS_RESPONSE)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(statusReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(statusReceiver, filter)
        }
        receiverRegistered = true
    }

    override fun onResume() {
        super.onResume()
        applyEdgeConfiguration()
        requestStatus()
    }

    override fun onStop() {
        if (receiverRegistered) {
            unregisterReceiver(statusReceiver)
            receiverRegistered = false
        }
        mainHandler.removeCallbacks(statusTimeoutRunnable)
        statusRequestPending = false
        super.onStop()
    }

    private fun buildUi() {
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            setPadding(dp(24), dp(28), dp(24), dp(28))
            setBackgroundColor(0xFFF4F6FA.toInt())
        }

        root.addView(TextView(this).apply {
            text = "CuM · Control ur MultiVerse"
            textSize = 23f
            setTextColor(0xFF172033.toInt())
            typeface = Typeface.DEFAULT_BOLD
        }, matchWidthWrap())

        root.addView(TextView(this).apply {
            text = "System gesture observer · proof of concept"
            textSize = 14f
            setTextColor(0xFF536176.toInt())
            setPadding(0, dp(7), 0, dp(6))
        }, matchWidthWrap())

        root.addView(TextView(this).apply {
            text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
            textSize = 12f
            setTextColor(0xFF64748B.toInt())
            setPadding(0, 0, 0, dp(18))
        }, matchWidthWrap())

        statusView = TextView(this).apply {
            text = "Waiting for the system-server hook…"
            textSize = 15f
            setTextColor(0xFF172033.toInt())
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setBackgroundColor(0xFFE2E8F0.toInt())
        }
        root.addView(statusView, matchWidthWrap())

        lastEventView = TextView(this).apply {
            text = "No input event received yet."
            textSize = 13f
            setTextColor(0xFF334155.toInt())
            setPadding(0, dp(14), 0, dp(18))
        }
        root.addView(lastEventView, matchWidthWrap())

        retryConnectionButton = Button(this).apply {
            text = "Check LSPosed connection"
            isEnabled = true
            setOnClickListener { requestStatus() }
        }
        root.addView(retryConnectionButton, matchWidthWrap())

        root.addView(TextView(this).apply {
            text = "Active edge triggers"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF172033.toInt())
            setPadding(0, dp(4), 0, dp(4))
        }, matchWidthWrap())

        leftEdgeCheckBox = CheckBox(this).apply {
            text = "Left edge · swipe inward"
            textSize = 14f
            isChecked = leftEdgeEnabled
        }
        root.addView(leftEdgeCheckBox, matchWidthWrap())

        rightEdgeCheckBox = CheckBox(this).apply {
            text = "Right edge · swipe inward"
            textSize = 14f
            isChecked = rightEdgeEnabled
        }
        root.addView(rightEdgeCheckBox, matchWidthWrap())

        leftEdgeCheckBox.setOnCheckedChangeListener { _, checked ->
            leftEdgeEnabled = checked
            preferences.edit().putBoolean(PREF_LEFT_EDGE, checked).apply()
            applyEdgeConfiguration()
            refreshButtons()
        }
        rightEdgeCheckBox.setOnCheckedChangeListener { _, checked ->
            rightEdgeEnabled = checked
            preferences.edit().putBoolean(PREF_RIGHT_EDGE, checked).apply()
            applyEdgeConfiguration()
            refreshButtons()
        }

        testAreaButton = Button(this).apply {
            text = "Open gesture test area"
            isEnabled = false
            setOnClickListener { openTestArea() }
        }
        root.addView(testAreaButton, matchWidthWrap())

        enableButton = Button(this).apply {
            text = "Enable observer"
            isEnabled = false
            setOnClickListener { setObserverEnabled(true) }
        }
        root.addView(enableButton, matchWidthWrap())

        disableButton = Button(this).apply {
            text = "Disable observer"
            isEnabled = false
            setOnClickListener { setObserverEnabled(false) }
        }
        root.addView(disableButton, matchWidthWrap())

        root.addView(TextView(this).apply {
            text = """
                Setup:
                1. Enable CuM in LSPosed for the System Framework scope (not the separate Android system-dialog process). See docs/LSPOSED.md.
                2. Reboot, open CuM, and choose the edge or edges to test.
                3. Enable the observer, then open the gesture test area.

                Test:
                • Tap outside the center card. The card should report that input reached system_server.
                • Swipe inward from an enabled edge. The card should report the detected edge.
                • Tap the center card to close the test area.
                • Tap the small CuM pill to stop observation immediately.

                This POC only observes. Android Back still runs normally, so the app underneath may navigate away.
                The center test card belongs to system_server and remains visible until you tap it.
            """.trimIndent()
            textSize = 13f
            setTextColor(0xFF39475C.toInt())
            setPadding(0, dp(20), 0, 0)
        }, matchWidthWrap())

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        }
        setContentView(scroll)
        refreshButtons()
    }

    private fun applyEdgeConfiguration() {
        if (!receiverRegistered) return
        sendBroadcast(
            Intent(PocContract.ACTION_CONFIGURE_EDGES)
                .setPackage(PocContract.SYSTEM_PACKAGE)
                .putExtra(PocContract.EXTRA_LEFT_EDGE_ENABLED, leftEdgeEnabled)
                .putExtra(PocContract.EXTRA_RIGHT_EDGE_ENABLED, rightEdgeEnabled)
        )
    }

    private fun setObserverEnabled(enabled: Boolean) {
        sendBroadcast(
            Intent(PocContract.ACTION_SET_ENABLED)
                .setPackage(PocContract.SYSTEM_PACKAGE)
                .putExtra(PocContract.EXTRA_ENABLED, enabled)
                .putExtra(PocContract.EXTRA_LEFT_EDGE_ENABLED, leftEdgeEnabled)
                .putExtra(PocContract.EXTRA_RIGHT_EDGE_ENABLED, rightEdgeEnabled)
        )
        statusView.text = if (enabled) {
            "Enabling observer… waiting for system_server."
        } else {
            "Disabling observer… waiting for system_server."
        }
        refreshButtons()
    }

    private fun openTestArea() {
        sendBroadcast(
            Intent(PocContract.ACTION_SHOW_TEST_AREA)
                .setPackage(PocContract.SYSTEM_PACKAGE)
        )
        lastEventView.text = "Opening the centered system test panel…"
    }

    private fun requestStatus() {
        if (!receiverRegistered) return
        mainHandler.removeCallbacks(statusTimeoutRunnable)
        statusRequestPending = true
        statusView.text = "Checking whether CuM's system-server hook is responding…"
        lastEventView.text = "Waiting up to ${STATUS_TIMEOUT_MS / 1000.0} seconds for a status reply."
        refreshButtons()
        runCatching {
            sendBroadcast(
                Intent(PocContract.ACTION_STATUS_REQUEST)
                    .setPackage(PocContract.SYSTEM_PACKAGE)
            )
        }.onFailure { error ->
            statusRequestPending = false
            statusView.text = "Could not send the status request: ${error.message}"
            lastEventView.text = "The request failed in the CuM app process before reaching system_server."
            refreshButtons()
            return
        }
        mainHandler.postDelayed(statusTimeoutRunnable, STATUS_TIMEOUT_MS)
    }

    private fun refreshButtons() {
        if (!::enableButton.isInitialized) return
        enableButton.isEnabled = hookReady && !observerEnabled && (leftEdgeEnabled || rightEdgeEnabled)
        disableButton.isEnabled = hookReady && observerEnabled
        testAreaButton.isEnabled = hookReady
        retryConnectionButton.isEnabled = true
        retryConnectionButton.text = if (statusRequestPending) "Check again" else "Check LSPosed connection"
    }

    private fun activeEdgesLabel(): String = buildList {
        if (leftEdgeEnabled) add("LEFT")
        if (rightEdgeEnabled) add("RIGHT")
    }.joinToString(" + ").ifBlank { "none" }

    private fun matchWidthWrap() =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

    companion object {
        private const val PREF_LEFT_EDGE = "left_edge_enabled"
        private const val PREF_RIGHT_EDGE = "right_edge_enabled"
        private const val STATUS_TIMEOUT_MS = 2500L
    }
}
