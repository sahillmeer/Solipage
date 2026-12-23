package org.solipage.app.ui.screens.reader

import kotlin.math.hypot

/**
 * Pure-Kotlin state machine classifying touch releases in the PDF reader.
 *
 * Key design choice:
 * - Single-tap fires **immediately on pointer-up (0 ms delay)** without waiting for Android's
 *   ~300 ms double-tap timeout.
 * - If a second intentional tap lands within the double-tap window and slop radius, the
 *   classifier emits [PdfTapAction.DoubleTap] carrying the pre-tap-1 controls visibility so
 *   the caller can immediately revert controls and trigger double-tap zoom.
 * - Scroll/pan drags, multi-touch pinches, long presses, and catch-fling taps never toggle controls.
 */
sealed interface PdfTapAction {
    data object Ignored : PdfTapAction
    data class SingleTap(val targetControlsVisible: Boolean) : PdfTapAction
    data class DoubleTap(val revertControlsTo: Boolean) : PdfTapAction
}

class PdfTapGestureClassifier(
    private val doubleTapTimeoutMs: Long = 300L,
    private val doubleTapMinTimeMs: Long = 40L,
    private val doubleTapSlopPx: Float = 96f,
    private val maxTapDurationMs: Long = 450L
) {
    private data class RecordedTap(
        val upTimeMs: Long,
        val x: Float,
        val y: Float,
        val controlsBeforeTap: Boolean
    )

    private var lastTap: RecordedTap? = null

    fun reset() {
        lastTap = null
    }

    fun classifyRelease(
        downTimeMs: Long,
        upTimeMs: Long,
        x: Float,
        y: Float,
        dragExceededSlop: Boolean,
        multiTouchSeen: Boolean,
        wasScrollingAtDown: Boolean,
        currentControlsVisible: Boolean
    ): PdfTapAction {
        if (multiTouchSeen || dragExceededSlop || wasScrollingAtDown) {
            lastTap = null
            return PdfTapAction.Ignored
        }

        val pressDuration = upTimeMs - downTimeMs
        if (pressDuration < 0L || pressDuration > maxTapDurationMs) {
            lastTap = null
            return PdfTapAction.Ignored
        }

        val previous = lastTap
        if (previous != null) {
            val elapsed = upTimeMs - previous.upTimeMs
            val distance = hypot((x - previous.x).toDouble(), (y - previous.y).toDouble()).toFloat()
            if (elapsed in doubleTapMinTimeMs..doubleTapTimeoutMs && distance <= doubleTapSlopPx) {
                lastTap = null
                return PdfTapAction.DoubleTap(revertControlsTo = previous.controlsBeforeTap)
            }
        }

        lastTap = RecordedTap(
            upTimeMs = upTimeMs,
            x = x,
            y = y,
            controlsBeforeTap = currentControlsVisible
        )
        return PdfTapAction.SingleTap(targetControlsVisible = !currentControlsVisible)
    }
}
