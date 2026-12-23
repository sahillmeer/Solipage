package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Test
import org.solipage.app.ui.screens.reader.PdfTapAction
import org.solipage.app.ui.screens.reader.PdfTapGestureClassifier

class PdfTapGestureClassifierTest {

    private fun classifier() = PdfTapGestureClassifier(
        doubleTapTimeoutMs = 300L,
        doubleTapMinTimeMs = 40L,
        doubleTapSlopPx = 96f,
        maxTapDurationMs = 450L
    )

    @Test
    fun singleTapTogglesControlsImmediately() {
        val c = classifier()
        val first = c.classifyRelease(
            downTimeMs = 100L,
            upTimeMs = 160L,
            x = 500f,
            y = 900f,
            dragExceededSlop = false,
            multiTouchSeen = false,
            wasScrollingAtDown = false,
            currentControlsVisible = false
        )
        assertEquals(PdfTapAction.SingleTap(targetControlsVisible = true), first)

        // Second tap after double-tap window toggles back off
        val second = c.classifyRelease(
            downTimeMs = 700L,
            upTimeMs = 760L,
            x = 500f,
            y = 900f,
            dragExceededSlop = false,
            multiTouchSeen = false,
            wasScrollingAtDown = false,
            currentControlsVisible = true
        )
        assertEquals(PdfTapAction.SingleTap(targetControlsVisible = false), second)
    }

    @Test
    fun doubleTapEmitsZoomAndRevertsControlsToPreTapState() {
        val c = classifier()
        assertEquals(
            PdfTapAction.SingleTap(true),
            c.classifyRelease(100L, 150L, 400f, 800f, false, false, false, currentControlsVisible = false)
        )
        // Second tap lands 140ms later, 12px away
        assertEquals(
            PdfTapAction.DoubleTap(revertControlsTo = false),
            c.classifyRelease(240L, 290L, 412f, 800f, false, false, false, currentControlsVisible = true)
        )

        // When controls started visible, double-tap restores them visible
        assertEquals(
            PdfTapAction.SingleTap(false),
            c.classifyRelease(1000L, 1040L, 400f, 800f, false, false, false, currentControlsVisible = true)
        )
        assertEquals(
            PdfTapAction.DoubleTap(revertControlsTo = true),
            c.classifyRelease(1120L, 1180L, 405f, 808f, false, false, false, currentControlsVisible = false)
        )
    }

    @Test
    fun distantQuickTapsAreTwoSingleTapsNotDoubleTap() {
        val c = classifier()
        assertEquals(
            PdfTapAction.SingleTap(true),
            c.classifyRelease(100L, 150L, 100f, 800f, false, false, false, currentControlsVisible = false)
        )
        assertEquals(
            PdfTapAction.SingleTap(false),
            c.classifyRelease(230L, 280L, 500f, 800f, false, false, false, currentControlsVisible = true)
        )
    }

    @Test
    fun tripleTapResetsCleanlyAfterDoubleTap() {
        val c = classifier()
        assertEquals(
            PdfTapAction.SingleTap(true),
            c.classifyRelease(100L, 140L, 300f, 600f, false, false, false, currentControlsVisible = false)
        )
        assertEquals(
            PdfTapAction.DoubleTap(revertControlsTo = false),
            c.classifyRelease(220L, 260L, 304f, 602f, false, false, false, currentControlsVisible = true)
        )
        assertEquals(
            PdfTapAction.SingleTap(true),
            c.classifyRelease(330L, 370L, 302f, 604f, false, false, false, currentControlsVisible = false)
        )
    }

    @Test
    fun pinchScrollPanLongPressAndFlingStopAreIgnoredAndResetHistory() {
        val c = classifier()
        // Seed a tap first to verify ignored gestures clear lastTap
        assertEquals(
            PdfTapAction.SingleTap(true),
            c.classifyRelease(100L, 140L, 300f, 600f, false, false, false, currentControlsVisible = false)
        )

        // Multi-touch pinch
        assertEquals(
            PdfTapAction.Ignored,
            c.classifyRelease(200L, 260L, 300f, 600f, false, multiTouchSeen = true, wasScrollingAtDown = false, currentControlsVisible = true)
        )
        // Next quick tap must be SingleTap, NOT DoubleTap
        assertEquals(
            PdfTapAction.SingleTap(false),
            c.classifyRelease(300L, 340L, 300f, 600f, false, false, false, currentControlsVisible = true)
        )

        // Drag / pan / swipe
        assertEquals(
            PdfTapAction.Ignored,
            c.classifyRelease(400L, 460L, 300f, 600f, dragExceededSlop = true, multiTouchSeen = false, wasScrollingAtDown = false, currentControlsVisible = false)
        )
        // Catch-fling tap while scrolling
        assertEquals(
            PdfTapAction.Ignored,
            c.classifyRelease(500L, 540L, 300f, 600f, dragExceededSlop = false, multiTouchSeen = false, wasScrollingAtDown = true, currentControlsVisible = false)
        )
        // Long press (> 450ms)
        assertEquals(
            PdfTapAction.Ignored,
            c.classifyRelease(600L, 1200L, 300f, 600f, dragExceededSlop = false, multiTouchSeen = false, wasScrollingAtDown = false, currentControlsVisible = false)
        )
    }
}
