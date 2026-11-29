package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.core.bridge.VectorBridgeContract
import com.example.ui.CumApp
import com.example.ui.CumViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: CumViewModel by viewModels()

    private val bridgeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            when (intent.action) {
                VectorBridgeContract.ACTION_GESTURE_EVENT -> {
                    val type = intent.getStringExtra(VectorBridgeContract.EXTRA_EVENT_TYPE) ?: return
                    val source = intent.getStringExtra(VectorBridgeContract.EXTRA_SOURCE) ?: "SystemHook"
                    val progress = intent.getFloatExtra(VectorBridgeContract.EXTRA_PROGRESS, 0f)
                    val detail = intent.getStringExtra(VectorBridgeContract.EXTRA_DETAIL).orEmpty()
                    viewModel.onSystemBridgeEventReceived(type, source, progress, detail)
                }
                VectorBridgeContract.ACTION_SYSTEMUI_HEARTBEAT -> {
                    val hooked = intent.getBooleanExtra(VectorBridgeContract.EXTRA_SYSTEMUI_HOOKED, false)
                    val detail = intent.getStringExtra(VectorBridgeContract.EXTRA_SYSTEMUI_DETAIL).orEmpty()
                    viewModel.onSystemUiHeartbeat(hooked, detail)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        registerBridgeReceiver()
        handleIncomingIntent(intent)
        setContent {
            CumApp(viewModel = viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshInstalledAppsAndHomeStatus()
        viewModel.refreshOverlayStatus()
        viewModel.verifyVectorStatus(silent = true)
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(bridgeReceiver) }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when {
            intent.action == VectorBridgeContract.ACTION_OPEN_CUM_RECENTS -> {
                viewModel.onSystemOpenRecentsRequested()
            }
            intent.action == VectorBridgeContract.ACTION_OPEN_GESTURE_LAB -> {
                viewModel.onOpenGestureLabRequested()
            }
            intent.categories?.contains(Intent.CATEGORY_HOME) == true -> {
                viewModel.onSystemHomeIntentReceived()
            }
        }
    }

    private fun registerBridgeReceiver() {
        val filter = IntentFilter().apply {
            addAction(VectorBridgeContract.ACTION_GESTURE_EVENT)
            addAction(VectorBridgeContract.ACTION_SYSTEMUI_HEARTBEAT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(bridgeReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(bridgeReceiver, filter)
        }
    }
}
