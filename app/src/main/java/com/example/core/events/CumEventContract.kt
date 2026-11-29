package com.example.core.events

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable

const val CUM_EVENT_CONTRACT_VERSION = 1

enum class CumEventType {
    GESTURE_STARTED,
    GESTURE_PROGRESS,
    GESTURE_FINISHED,
    GESTURE_CANCELLED,
    HOME_REQUESTED,
    RECENTS_REQUESTED,
    APP_TRANSITION_STARTED,
    APP_TRANSITION_FINISHED
}

@Serializable
data class SourceBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
}

@Serializable
data class CumEventRecord(
    val id: Long,
    val contractVersion: Int = CUM_EVENT_CONTRACT_VERSION,
    val type: CumEventType,
    val source: String,
    val progress: Float? = null,
    val packageName: String? = null,
    val bounds: SourceBounds? = null,
    val detail: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)

@Serializable
data class GestureLabConfig(
    val edgeZoneWidthDp: Float = 28f,
    val commitThreshold: Float = 0.34f,
    val transitionSpringStiffness: Float = 420f,
    val transitionDampingRatio: Float = 0.82f,
    val showTelemetryHud: Boolean = false,
    val floatingOverlayEnabled: Boolean = false,
    val overlayArmedBootCount: Int = -1,
    val overlayArmedWallTimeMs: Long = 0L,
    val inAppRescuePillEnabled: Boolean = true
)

class CumEventBus {
    private val _events = MutableSharedFlow<CumEventRecord>(extraBufferCapacity = 64)
    val events: SharedFlow<CumEventRecord> = _events.asSharedFlow()

    private val _history = MutableStateFlow<List<CumEventRecord>>(emptyList())
    val history: StateFlow<List<CumEventRecord>> = _history.asStateFlow()

    private var sequence = 0L

    fun emit(
        type: CumEventType,
        source: String,
        progress: Float? = null,
        packageName: String? = null,
        bounds: SourceBounds? = null,
        detail: String = ""
    ) {
        val record = CumEventRecord(
            id = ++sequence,
            type = type,
            source = source,
            progress = progress,
            packageName = packageName,
            bounds = bounds,
            detail = detail
        )
        _events.tryEmit(record)
        _history.update { current ->
            (listOf(record) + current).take(60)
        }
    }

    fun clearHistory() {
        _history.value = emptyList()
    }
}
