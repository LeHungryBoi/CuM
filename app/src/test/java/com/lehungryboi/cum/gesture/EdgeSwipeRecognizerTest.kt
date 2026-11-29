package com.lehungryboi.cum.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EdgeSwipeRecognizerTest {
    private fun recognizer(
        edges: Set<EdgeSwipeRecognizer.Edge> = setOf(EdgeSwipeRecognizer.Edge.LEFT, EdgeSwipeRecognizer.Edge.RIGHT)
    ) = EdgeSwipeRecognizer(
        edgeWidthPx = 48f,
        minimumDistancePx = 120f,
        maximumDurationMs = 900L,
        enabledEdges = edges
    )

    @Test
    fun recognizesRightEdgeSwipeMovingLeft() {
        val detector = recognizer()
        assertNull(detector.onEvent(EdgeSwipeRecognizer.Action.DOWN, 990f, 500f, 100L, 1000f))
        assertNull(detector.onEvent(EdgeSwipeRecognizer.Action.MOVE, 820f, 505f, 180L, 1000f))
        assertEquals(
            EdgeSwipeRecognizer.Edge.RIGHT,
            detector.onEvent(EdgeSwipeRecognizer.Action.UP, 820f, 505f, 220L, 1000f)
        )
    }

    @Test
    fun recognizesLeftEdgeSwipeMovingRight() {
        val detector = recognizer()
        assertNull(detector.onEvent(EdgeSwipeRecognizer.Action.DOWN, 10f, 500f, 100L, 1000f))
        assertNull(detector.onEvent(EdgeSwipeRecognizer.Action.MOVE, 170f, 505f, 180L, 1000f))
        assertEquals(
            EdgeSwipeRecognizer.Edge.LEFT,
            detector.onEvent(EdgeSwipeRecognizer.Action.UP, 170f, 505f, 220L, 1000f)
        )
    }

    @Test
    fun ignoresGestureFromDisabledEdge() {
        val detector = recognizer(setOf(EdgeSwipeRecognizer.Edge.RIGHT))
        detector.onEvent(EdgeSwipeRecognizer.Action.DOWN, 10f, 500f, 100L, 1000f)
        assertNull(detector.onEvent(EdgeSwipeRecognizer.Action.UP, 170f, 500f, 200L, 1000f))
    }

    @Test
    fun ignoresSwipeThatStartsAwayFromEitherEdge() {
        val detector = recognizer()
        detector.onEvent(EdgeSwipeRecognizer.Action.DOWN, 800f, 500f, 100L, 1000f)
        assertNull(detector.onEvent(EdgeSwipeRecognizer.Action.UP, 600f, 500f, 200L, 1000f))
    }

    @Test
    fun ignoresGestureMovingOutward() {
        val detector = recognizer()
        detector.onEvent(EdgeSwipeRecognizer.Action.DOWN, 990f, 500f, 100L, 1000f)
        assertNull(detector.onEvent(EdgeSwipeRecognizer.Action.UP, 995f, 500f, 200L, 1000f))
    }

    @Test
    fun ignoresSlowOrHighlyDiagonalGesture() {
        val slow = recognizer()
        slow.onEvent(EdgeSwipeRecognizer.Action.DOWN, 990f, 500f, 100L, 1000f)
        assertNull(slow.onEvent(EdgeSwipeRecognizer.Action.UP, 800f, 500f, 1200L, 1000f))

        val diagonal = recognizer()
        diagonal.onEvent(EdgeSwipeRecognizer.Action.DOWN, 990f, 100f, 100L, 1000f)
        assertNull(diagonal.onEvent(EdgeSwipeRecognizer.Action.UP, 800f, 400f, 250L, 1000f))
    }

    @Test
    fun cancelAndMultiTouchResetTheSession() {
        val detector = recognizer()
        detector.onEvent(EdgeSwipeRecognizer.Action.DOWN, 990f, 500f, 100L, 1000f)
        detector.onEvent(
            EdgeSwipeRecognizer.Action.MOVE,
            850f,
            500f,
            150L,
            1000f,
            pointerCount = 2
        )
        assertNull(detector.onEvent(EdgeSwipeRecognizer.Action.UP, 800f, 500f, 200L, 1000f))

        detector.onEvent(EdgeSwipeRecognizer.Action.DOWN, 990f, 500f, 300L, 1000f)
        detector.onEvent(EdgeSwipeRecognizer.Action.CANCEL, 800f, 500f, 350L, 1000f)
        assertNull(detector.onEvent(EdgeSwipeRecognizer.Action.UP, 700f, 500f, 400L, 1000f))
    }
}
