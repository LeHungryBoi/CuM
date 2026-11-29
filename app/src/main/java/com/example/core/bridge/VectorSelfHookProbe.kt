package com.example.core.bridge

import androidx.annotation.Keep

@Keep
object VectorSelfHookProbe {
    @JvmStatic
    fun isModuleHooked(): Boolean = false
}

data class VectorServiceStatus(
    val isServiceBound: Boolean = false,
    val frameworkName: String = "Unavailable",
    val frameworkVersion: String = "-",
    val apiVersion: Int = 0,
    val grantedScopes: Set<String> = emptySet(),
    val selfHookInjected: Boolean = false,
    val systemServerHookActive: Boolean = false,
    val inputHookActive: Boolean = false,
    val remotePreferencesReady: Boolean = false,
    val systemUiHookActive: Boolean = false,
    val systemUiDetail: String = "Awaiting SystemUI heartbeat",
    val lastVerifiedMillis: Long? = null,
    val diagnosticSummary: String = "Tap Verify Vector to probe framework binding and system hooks."
)
