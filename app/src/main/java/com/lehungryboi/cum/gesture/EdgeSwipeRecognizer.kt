package com.lehungryboi.cum.gesture

import kotlin.math.abs

/**
 * Recognizes a completed inward swipe from one configured screen edge.
 *
 * It only observes the event stream. It never consumes or mutates an InputEvent.
 */
class EdgeSwipeRecognizer(
    private var edgeWidthPx: Float,
    private var minimumDistancePx: Float,
    private val maximumDurationMs: Long = 900L,
    private val maximumCrossAxisRatio: Float = 0.85f,
    enabledEdges: Set<Edge> = setOf(Edge.RIGHT)
) {
    enum class Edge {
        LEFT,
        RIGHT
    }

    enum class Action {
        DOWN,
        MOVE,
        UP,
        CANCEL,
        OTHER
    }

    private data class Session(
        val edge: Edge,
        val startX: Float,
        val startY: Float,
        val startTimeMs: Long
    )

    private var enabledEdges = enabledEdges.toSet()
    private var session: Session? = null

    @Synchronized
    fun onEvent(
        action: Action,
        x: Float,
        y: Float,
        eventTimeMs: Long,
        screenWidthPx: Float,
        pointerCount: Int = 1
    ): Edge? {
        if (pointerCount != 1 || screenWidthPx <= 0f) {
            reset()
            return null
        }

        when (action) {
            Action.DOWN -> {
                val edge = edgeAt(x, screenWidthPx)
                session = edge?.takeIf { it in enabledEdges }?.let {
                    Session(it, x, y, eventTimeMs)
                }
                return null
            }

            Action.MOVE -> {
                val active = session ?: return null
                if (eventTimeMs < active.startTimeMs ||
                    eventTimeMs - active.startTimeMs > maximumDurationMs
                ) {
                    reset()
                }
                return null
            }

            Action.UP -> {
                val active = session
                reset()
                if (active == null) return null

                val elapsed = eventTimeMs - active.startTimeMs
                val deltaX = x - active.startX
                val deltaY = y - active.startY
                val movedInward = when (active.edge) {
                    Edge.LEFT -> deltaX >= minimumDistancePx
                    Edge.RIGHT -> deltaX <= -minimumDistancePx
                }

                return active.edge.takeIf {
                    elapsed in 0L..maximumDurationMs &&
                        movedInward &&
                        abs(deltaY) <= abs(deltaX) * maximumCrossAxisRatio
                }
            }

            Action.CANCEL -> {
                reset()
                return null
            }

            Action.OTHER -> return null
        }
    }

    @Synchronized
    fun edgeAt(x: Float, screenWidthPx: Float): Edge? {
        if (screenWidthPx <= 0f) return null
        return when {
            x >= 0f && x <= edgeWidthPx -> Edge.LEFT
            x >= screenWidthPx - edgeWidthPx && x <= screenWidthPx + 1f -> Edge.RIGHT
            else -> null
        }
    }

    @Synchronized
    fun isEnabled(edge: Edge): Boolean = edge in enabledEdges

    @Synchronized
    fun updateEnabledEdges(edges: Set<Edge>) {
        enabledEdges = edges.toSet()
        val activeEdge = session?.edge
        if (activeEdge != null && activeEdge !in enabledEdges) {
            reset()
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
