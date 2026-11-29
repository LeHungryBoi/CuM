package com.lehungryboi.cum.ui

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.lehungryboi.cum.PocContract
import com.lehungryboi.cum.BuildConfig

class MainActivity : Activity() {
    private lateinit var statusView: TextView
    private lateinit var lastEventView: TextView
    private lateinit var enableButton: Button
    private lateinit var disableButton: Button
    private var receiverRegistered = false

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != PocContract.ACTION_STATUS_RESPONSE) return
            if (Build.VERSION.SDK_INT >= 34 && sentFromUid != Process.SYSTEM_UID) return

            val hookReady = intent.getBooleanExtra(PocContract.EXTRA_HOOK_READY, false)
            val enabled = intent.getBooleanExtra(PocContract.EXTRA_ENABLED, false)
            val error = intent.getStringExtra(PocContract.EXTRA_ERROR).orEmpty()
            val lastEvent = intent.getStringExtra(PocContract.EXTRA_LAST_EVENT).orEmpty()

            statusView.text = when {
                !hookReady -> "System hook has not responded. Enable CuM in LSPosed under the android scope, then reboot."
                enabled -> "ARMED · right-edge swipe observer is active."
                else -> "Hook loaded · POC is disabled."
            }
            if (error.isNotBlank()) {
                statusView.text = "$error\n\n${statusView.text}"
            }
            lastEventView.text = lastEvent.ifBlank { "No system event received yet." }
            enableButton.isEnabled = hookReady && !enabled
            disableButton.isEnabled = hookReady && enabled
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        requestStatus()
    }

    override fun onStop() {
        if (receiverRegistered) {
            unregisterReceiver(statusReceiver)
            receiverRegistered = false
        }
        super.onStop()
    }

    private fun buildUi() {
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            setPadding(dp(24), dp(28), dp(24), dp(24))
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
            textSize = 15f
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
            text = "No system event received yet."
            textSize = 13f
            setTextColor(0xFF536176.toInt())
            setPadding(0, dp(14), 0, dp(18))
        }
        root.addView(lastEventView, matchWidthWrap())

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
                1. Install this APK.
                2. Enable CuM in LSPosed for the android / System Framework scope.
                3. Reboot, open CuM, then enable the observer.

                Test:
                • Swipe inward from the right edge.
                • The floating CuM pill should briefly say RIGHT EDGE SEEN.
                • Android Back is intentionally NOT consumed in this POC.
                • Tap the floating pill at any time to stop observation immediately.

                Safety:
                The observer is disarmed by default after every system-server restart.
                The floating stop control is shown before input observation is armed.
            """.trimIndent()
            textSize = 13f
            setTextColor(0xFF39475C.toInt())
            setPadding(0, dp(22), 0, 0)
        }, matchWidthWrap())

        setContentView(root)
    }

    private fun setObserverEnabled(enabled: Boolean) {
        val intent = Intent(PocContract.ACTION_SET_ENABLED)
            .setPackage(PocContract.SYSTEM_PACKAGE)
            .putExtra(PocContract.EXTRA_ENABLED, enabled)
        sendBroadcast(intent)
        statusView.text = if (enabled) {
            "Enabling… waiting for the system-server response."
        } else {
            "Disabling… waiting for the system-server response."
        }
        enableButton.isEnabled = false
        disableButton.isEnabled = false
    }

    private fun requestStatus() {
        sendBroadcast(
            Intent(PocContract.ACTION_STATUS_REQUEST)
                .setPackage(PocContract.SYSTEM_PACKAGE)
        )
    }

    private fun matchWidthWrap() =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
}
