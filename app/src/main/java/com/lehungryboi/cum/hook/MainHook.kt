package com.lehungryboi.cum.hook

import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam

/** Vector's modern libxposed entry point. */
class MainHook : XposedModule() {

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        super.onModuleLoaded(param)
        log(
            Log.INFO,
            TAG,
            "Module loaded in ${param.processName}; framework=$frameworkName " +
                "$frameworkVersion ($frameworkVersionCode), libxposed API=$apiVersion"
        )
    }

    override fun onSystemServerStarting(param: SystemServerStartingParam) {
        super.onSystemServerStarting(param)
        log(Log.INFO, TAG, "Vector dispatched onSystemServerStarting; classLoader=${param.classLoader}")
        try {
            SystemServerRuntime.install(this, param.classLoader)
        } catch (error: Throwable) {
            log(Log.ERROR, TAG, "Uncaught system-server installation error", error)
        }
    }

    companion object {
        private const val TAG = "CuM"
    }
}
