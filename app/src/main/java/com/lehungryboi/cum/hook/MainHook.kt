package com.lehungryboi.cum.hook

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage

class MainHook : IXposedHookLoadPackage {
    override fun handleLoadPackage(loadPackageParam: XC_LoadPackage.LoadPackageParam) {
        val packageName = loadPackageParam.packageName
        val processName = loadPackageParam.processName

        // Keep this entry log: it proves whether LSPosed actually dispatched the
        // legacy callback, and records the package/process aliases used by the ROM.
        XposedBridge.log(
            "CuM: handleLoadPackage received package=$packageName, process=$processName"
        )

        // Legacy Xposed calls system_server "android". Some LSPosed/ROM combinations
        // expose it as "system" instead. Do not confuse Android's separate *:ui processes.
        val isSystemServer = processName == "system_server" ||
            processName == "system" ||
            (packageName == "android" &&
                processName != "android:ui" &&
                processName != "system:ui")

        if (!isSystemServer) return

        XposedBridge.log("CuM: matched system_server; beginning hook installation.")
        try {
            SystemServerRuntime.install(loadPackageParam)
        } catch (error: Throwable) {
            XposedBridge.log("CuM: unhandled system hook installation error: ${error.message}")
            XposedBridge.log(error)
        }
    }
}
