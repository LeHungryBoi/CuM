package com.lehungryboi.cum.hook

import android.view.InputEvent
import de.robv.android.xposed.XposedHelpers
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import android.os.Binder

/**
 * Activates the InputManagerService filter path without replacing an existing filter.
 *
 * When no filter exists, a tiny IInputFilter proxy forwards every event unchanged.
 * The system-server hook observes the event before the normal filter method continues.
 */
internal class InputFilterBridge(
    private val classLoader: ClassLoader,
    private val log: (String) -> Unit
) {
    private var ownedProxy: Any? = null

    fun ensureInstalled(service: Any): String {
        val existing = runCatching {
            XposedHelpers.getObjectField(service, "mInputFilter")
        }.getOrNull()

        if (existing != null) {
            return if (enableNativeFilter(service)) {
                "Using the existing system input filter."
            } else {
                throw IllegalStateException("An input filter exists, but the native filter path could not be enabled.")
            }
        }

        if (ownedProxy == null) {
            ownedProxy = createPassThroughFilter()
        }

        setInputFilter(service, ownedProxy)
        if (!enableNativeFilter(service)) {
            runCatching { setInputFilter(service, null) }
            ownedProxy = null
            throw IllegalStateException("Could not enable InputManagerService's native input filter.")
        }

        return "Installed a pass-through input filter; all events are forwarded unchanged."
    }

    fun reinstallAfterExternalFilterRemoval(service: Any) {
        val current = runCatching {
            XposedHelpers.getObjectField(service, "mInputFilter")
        }.getOrNull()

        if (current == null) {
            ensureInstalled(service)
        }
    }

    fun removeIfOwned(service: Any) {
        val proxy = ownedProxy ?: return
        val current = runCatching {
            XposedHelpers.getObjectField(service, "mInputFilter")
        }.getOrNull()

        if (current === proxy) {
            runCatching { setInputFilter(service, null) }
                .onFailure { log("Could not remove CuM's pass-through filter: ${it.message}") }
        }
        ownedProxy = null
    }

    private fun createPassThroughFilter(): Any {
        val filterClass = XposedHelpers.findClass("android.view.IInputFilter", classLoader)
        val hostClass = XposedHelpers.findClass("android.view.IInputFilterHost", classLoader)
        val sendInputEvent = hostClass.getMethod(
            "sendInputEvent",
            InputEvent::class.java,
            Int::class.javaPrimitiveType!!
        )
        val binder = Binder()

        return Proxy.newProxyInstance(
            classLoader,
            arrayOf(filterClass),
            InvocationHandler { proxy, method, args ->
                when (method.name) {
                    "install" -> {
                        currentHost = args?.getOrNull(0)
                        null
                    }
                    "uninstall" -> {
                        currentHost = null
                        null
                    }
                    "asBinder" -> binder
                    "filterInputEvent" -> {
                        val event = args?.getOrNull(0) as? InputEvent
                        val policyFlags = args?.getOrNull(1) as? Int ?: 0
                        val resolvedHost = currentHost
                        if (resolvedHost != null && event != null) {
                            try {
                                sendInputEvent.invoke(resolvedHost, event, policyFlags)
                            } catch (error: Throwable) {
                                log("Pass-through input forwarding failed: ${error.message}")
                            }
                        }
                        null
                    }
                    "hashCode" -> System.identityHashCode(proxy)
                    "equals" -> proxy === args?.getOrNull(0)
                    "toString" -> "CuM-PocInputFilter"
                    else -> null
                }
            }
        )
    }

    @Volatile
    private var currentHost: Any? = null

    private fun setInputFilter(service: Any, filter: Any?) {
        val method = service.javaClass.declaredMethods.firstOrNull {
            it.name == "setInputFilter" &&
                it.parameterTypes.size == 1 &&
                it.parameterTypes[0].name == "android.view.IInputFilter"
        } ?: throw NoSuchMethodException("InputManagerService.setInputFilter(IInputFilter) was not found.")

        method.isAccessible = true
        method.invoke(service, filter)
    }

    private fun enableNativeFilter(service: Any): Boolean {
        val native = runCatching {
            XposedHelpers.getObjectField(service, "mNative")
        }.getOrNull()

        if (native != null) {
            val setter = native.javaClass.declaredMethods.firstOrNull {
                it.name == "setInputFilterEnabled" &&
                    it.parameterTypes.contentEquals(arrayOf(Boolean::class.javaPrimitiveType!!))
            }
            if (setter != null) {
                return runCatching {
                    setter.isAccessible = true
                    setter.invoke(native, true)
                    true
                }.getOrDefault(false)
            }
        }

        // Compatibility fallback for older InputManagerService implementations.
        return runCatching {
            val nativeSetter = service.javaClass.getDeclaredMethod(
                "nativeSetInputFilterEnabled",
                Long::class.javaPrimitiveType!!,
                Boolean::class.javaPrimitiveType!!
            )
            nativeSetter.isAccessible = true
            val pointer = XposedHelpers.getLongField(service, "mPtr")
            nativeSetter.invoke(null, pointer, true)
            true
        }.getOrDefault(false)
    }
}
