package com.lehungryboi.cum.gesture

import kotlin.math.abs

/**
 * Recognizes one right-edge swipe moving left.
 *
 * This class only recognizes a completed gesture. It does not consume or mutate input events.
 */
class RightEdgeSwipeRecognizer(
    private var edgeWidthPx: Float,
    private var minimumDistancePx: Float,
    private val maximumDurationMs: Long = 900L,
    private val maximumCrossAxisRatio: Float = 0.85f
) {
    enum class Action {
        DOWN,
        MOVE,
        UP,
        CANCEL,
        OTHER
    }

    private data class Session(
        val startX: Float,
        val startY: Float,
        val startTimeMs: Long
    )

    private var session: Session? = null

    @Synchronized
    fun onEvent(
        action: Action,
        x: Float,
        y: Float,
        eventTimeMs: Long,
        screenWidthPx: Float,
        pointerCount: Int = 1
    ): Boolean {
        if (pointerCount != 1 || screenWidthPx <= 0f) {
            reset()
            return false
        }

        when (action) {
            Action.DOWN -> {
                session = if (x >= screenWidthPx - edgeWidthPx && x <= screenWidthPx + 1f) {
                    Session(x, y, eventTimeMs)
                } else {
                    null
                }
                return false
            }

            Action.MOVE -> {
                val active = session ?: return false
                if (eventTimeMs < active.startTimeMs ||
                    eventTimeMs - active.startTimeMs > maximumDurationMs
                ) {
                    reset()
                }
                return false
            }

            Action.UP -> {
                val active = session
                reset()
                if (active == null) return false

                val elapsed = eventTimeMs - active.startTimeMs
                val deltaX = x - active.startX
                val deltaY = y - active.startY

                return elapsed in 0L..maximumDurationMs &&
                    deltaX <= -minimumDistancePx &&
                    abs(deltaY) <= abs(deltaX) * maximumCrossAxisRatio
            }

            Action.CANCEL -> {
                reset()
                return false
            }

            Action.OTHER -> return false
        }
    }

    @Synchronized
    fun updateThresholds(edgeWidthPx: Float, minimumDistancePx: Float) {
        this.edgeWidthPx = edgeWidthPx.coerceAtLeast(1f)
        this.minimumDistancePx = minimumDistancePx.coerceAtLeast(1f)
    }

    @Synchronized
    fun reset() {
        session = null
    }
}
