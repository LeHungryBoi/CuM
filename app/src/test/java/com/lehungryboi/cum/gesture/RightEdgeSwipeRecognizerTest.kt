package com.lehungryboi.cum.gesture

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RightEdgeSwipeRecognizerTest {
    private fun recognizer() = RightEdgeSwipeRecognizer(
        edgeWidthPx = 48f,
        minimumDistancePx = 120f,
        maximumDurationMs = 900L
    )

    @Test
    fun recognizesRightEdgeSwipeMovingLeft() {
        val detector = recognizer()
        assertFalse(detector.onEvent(RightEdgeSwipeRecognizer.Action.DOWN, 990f, 500f, 100L, 1000f))
        assertFalse(detector.onEvent(RightEdgeSwipeRecognizer.Action.MOVE, 820f, 505f, 180L, 1000f))
        assertTrue(detector.onEvent(RightEdgeSwipeRecognizer.Action.UP, 820f, 505f, 220L, 1000f))
    }

    @Test
    fun ignoresSwipeThatStartsAwayFromRightEdge() {
        val detector = recognizer()
        detector.onEvent(RightEdgeSwipeRecognizer.Action.DOWN, 800f, 500f, 100L, 1000f)
        assertFalse(detector.onEvent(RightEdgeSwipeRecognizer.Action.UP, 600f, 500f, 200L, 1000f))
    }

    @Test
    fun ignoresSwipeMovingOutward() {
        val detector = recognizer()
        detector.onEvent(RightEdgeSwipeRecognizer.Action.DOWN, 990f, 500f, 100L, 1000f)
        assertFalse(detector.onEvent(RightEdgeSwipeRecognizer.Action.UP, 990f, 500f, 200L, 1000f))
    }

    @Test
    fun ignoresSlowOrHighlyDiagonalGesture() {
        val slow = recognizer()
        slow.onEvent(RightEdgeSwipeRecognizer.Action.DOWN, 990f, 500f, 100L, 1000f)
        assertFalse(slow.onEvent(RightEdgeSwipeRecognizer.Action.UP, 800f, 500f, 1200L, 1000f))

        val diagonal = recognizer()
        diagonal.onEvent(RightEdgeSwipeRecognizer.Action.DOWN, 990f, 100f, 100L, 1000f)
        assertFalse(diagonal.onEvent(RightEdgeSwipeRecognizer.Action.UP, 800f, 400f, 250L, 1000f))
    }

    @Test
    fun cancelAndMultiTouchResetTheSession() {
        val detector = recognizer()
        detector.onEvent(RightEdgeSwipeRecognizer.Action.DOWN, 990f, 500f, 100L, 1000f)
        assertFalse(
            detector.onEvent(
                RightEdgeSwipeRecognizer.Action.MOVE,
                850f,
                500f,
                150L,
                1000f,
                pointerCount = 2
            )
        )
        assertFalse(detector.onEvent(RightEdgeSwipeRecognizer.Action.UP, 800f, 500f, 200L, 1000f))
    }
}
