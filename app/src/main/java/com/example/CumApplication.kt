package com.example

import android.app.Application
import com.example.core.bridge.VectorBridgeClient
import com.example.core.events.CumEventBus

class CumApplication : Application() {

    val eventBus: CumEventBus by lazy { CumEventBus() }
    val vectorBridge: VectorBridgeClient by lazy { VectorBridgeClient(this) }

    override fun onCreate() {
        super.onCreate()
        vectorBridge.initialize()
    }
}
