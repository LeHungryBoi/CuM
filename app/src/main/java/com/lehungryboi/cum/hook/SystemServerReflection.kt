package com.lehungryboi.cum.hook

import java.lang.reflect.Field

/** Narrow reflection helper for hidden system_server fields. */
internal object SystemServerReflection {
    fun getObjectField(receiver: Any, name: String): Any? =
        findField(receiver.javaClass, name).get(receiver)

    fun getLongField(receiver: Any, name: String): Long =
        findField(receiver.javaClass, name).getLong(receiver)

    private fun findField(type: Class<*>, name: String): Field {
        var current: Class<*>? = type
        while (current != null) {
            try {
                return current.getDeclaredField(name).apply { isAccessible = true }
            } catch (_: NoSuchFieldException) {
                current = current.superclass
            }
        }
        throw NoSuchFieldException("${type.name}.$name")
    }
}
