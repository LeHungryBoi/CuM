package com.lehungryboi.cum.hook

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage

class MainHook : IXposedHookLoadPackage {
    override fun handleLoadPackage(loadPackageParam: XC_LoadPackage.LoadPackageParam) {
        if (loadPackageParam.packageName != "android") return

        try {
            SystemServerRuntime.install(loadPackageParam)
        } catch (error: Throwable) {
            XposedBridge.log("CuM: Unhandled system hook installation error: ${error.message}")
        }
    }
}
