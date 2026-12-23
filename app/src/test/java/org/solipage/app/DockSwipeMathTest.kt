package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.ui.components.DockSwipeMath

class DockSwipeMathTest {

    @Test
    fun swipingLeftAdvancesToNextDestination() {
        val progress = DockSwipeMath.dragProgress(
            startIndex = 1,
            totalCount = 5,
            totalDragPx = -50f,
            tabWidthPx = 100f
        )
        assertEquals(1.5f, progress, 0.001f)

        val target = DockSwipeMath.resolveTargetIndex(
            startIndex = 1,
            totalCount = 5,
            totalDragPx = -40f,
            tabWidthPx = 100f
        )
        assertEquals(2, target)
    }

    @Test
    fun swipingRightMovesToPreviousDestination() {
        val progress = DockSwipeMath.dragProgress(
            startIndex = 2,
            totalCount = 5,
            totalDragPx = 50f,
            tabWidthPx = 100f
        )
        assertEquals(1.5f, progress, 0.001f)

        val target = DockSwipeMath.resolveTargetIndex(
            startIndex = 2,
            totalCount = 5,
            totalDragPx = 40f,
            tabWidthPx = 100f
        )
        assertEquals(1, target)
    }

    @Test
    fun smallSwipeBelowThresholdSnapsBack() {
        assertEquals(
            2,
            DockSwipeMath.resolveTargetIndex(startIndex = 2, totalCount = 5, totalDragPx = -15f, tabWidthPx = 100f)
        )
        assertEquals(
            2,
            DockSwipeMath.resolveTargetIndex(startIndex = 2, totalCount = 5, totalDragPx = 15f, tabWidthPx = 100f)
        )
    }

    @Test
    fun largeGestureNeverSkipsMultipleDestinations() {
        assertEquals(
            2,
            DockSwipeMath.resolveTargetIndex(startIndex = 1, totalCount = 5, totalDragPx = -450f, tabWidthPx = 100f)
        )
        assertEquals(
            2,
            DockSwipeMath.resolveTargetIndex(startIndex = 3, totalCount = 5, totalDragPx = 450f, tabWidthPx = 100f)
        )
    }

    @Test
    fun clampsAndResistsAtFirstAndLastDestinations() {
        val leftOvershoot = DockSwipeMath.dragProgress(startIndex = 0, totalCount = 5, totalDragPx = 80f, tabWidthPx = 100f)
        assertTrue(leftOvershoot < 0f && leftOvershoot > -0.3f)
        assertEquals(
            0,
            DockSwipeMath.resolveTargetIndex(startIndex = 0, totalCount = 5, totalDragPx = 200f, tabWidthPx = 100f)
        )

        val rightOvershoot = DockSwipeMath.dragProgress(startIndex = 4, totalCount = 5, totalDragPx = -80f, tabWidthPx = 100f)
        assertTrue(rightOvershoot > 4f && rightOvershoot < 4.3f)
        assertEquals(
            4,
            DockSwipeMath.resolveTargetIndex(startIndex = 4, totalCount = 5, totalDragPx = -200f, tabWidthPx = 100f)
        )
    }

    @Test
    fun handlesDegenerateInputsSafely() {
        assertEquals(0f, DockSwipeMath.dragProgress(0, 1, -50f, 100f), 0.001f)
        assertEquals(0, DockSwipeMath.resolveTargetIndex(0, 5, -50f, 0f))
    }
}
