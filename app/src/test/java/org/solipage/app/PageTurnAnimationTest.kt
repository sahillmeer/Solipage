package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.data.pdf.EffectivePageTransition
import org.solipage.app.data.pdf.PdfTransitionPolicy
import org.solipage.app.data.pdf.ReaderScrollMode
import org.solipage.app.data.prefs.AppPreferences
import org.solipage.app.data.reader.PageTurnCoordinator
import org.solipage.app.data.reader.PageTurnDirection
import org.solipage.app.data.reader.PageTurnDuration
import org.solipage.app.data.reader.PageTurnFormat
import org.solipage.app.data.reader.PageTurnMath
import org.solipage.app.data.reader.PageTurnPolicy
import org.solipage.app.domain.PageTransitionStyle

class PageTurnAnimationTest {

    @Test
    fun policyResolvesAllStylesFormatsDurationsAndFallbacks() {
        val pdfCurl = PageTurnPolicy.resolve(
            style = PageTransitionStyle.PAGE_CURL,
            duration = PageTurnDuration.SLOW,
            scrollMode = ReaderScrollMode.HORIZONTAL,
            reducedMotion = false,
            format = PageTurnFormat.PDF
        )
        assertEquals(EffectivePageTransition.PAGE_CURL, pdfCurl.effective)
        assertEquals(620, pdfCurl.durationMs)
        assertFalse(pdfCurl.isFallback)

        val epubFlip = PageTurnPolicy.resolve(
            style = PageTransitionStyle.FLIP_3D,
            duration = PageTurnDuration.FAST,
            scrollMode = ReaderScrollMode.HORIZONTAL,
            reducedMotion = false,
            format = PageTurnFormat.EPUB
        )
        assertEquals(EffectivePageTransition.FLIP_3D, epubFlip.effective)
        assertEquals(260, epubFlip.durationMs)
        assertFalse(epubFlip.isFallback)
        assertNotNull(epubFlip.fallbackReason) // Notes WebView swipe limitation honestly

        // Continuous vertical scroll falls back to Slide
        val verticalCurl = PageTurnPolicy.resolve(
            style = PageTransitionStyle.PAGE_CURL,
            scrollMode = ReaderScrollMode.VERTICAL
        )
        assertEquals(EffectivePageTransition.SLIDE, verticalCurl.effective)
        assertTrue(verticalCurl.isFallback)

        // Unsupported device capability falls back cleanly to Slide
        val unsupportedFlip = PageTurnPolicy.resolve(
            style = PageTransitionStyle.FLIP_3D,
            supportsAdvancedEffects = false
        )
        assertEquals(EffectivePageTransition.SLIDE, unsupportedFlip.effective)
        assertTrue(unsupportedFlip.isFallback)

        // Reduced motion always forces Instant with 0ms duration
        val reduced = PageTurnPolicy.resolve(
            style = PageTransitionStyle.PAGE_CURL,
            duration = PageTurnDuration.SLOW,
            reducedMotion = true
        )
        assertEquals(EffectivePageTransition.INSTANT, reduced.effective)
        assertEquals(0, reduced.durationMs)
        assertFalse(reduced.isFallback)
    }

    @Test
    fun coordinatorLocksOverlappingTurnsAndHandlesRapidReset() {
        val coordinator = PageTurnCoordinator()
        assertFalse(coordinator.isAnimating)

        assertTrue(coordinator.tryStart(PageTurnDirection.FORWARD, fromPageIndex = 2, toPageIndex = 3))
        assertTrue(coordinator.isAnimating)
        // Overlapping turn rejected safely
        assertFalse(coordinator.tryStart(PageTurnDirection.BACKWARD, fromPageIndex = 3, toPageIndex = 2))

        coordinator.updateProgress(0.45f)
        assertEquals(0.45f, coordinator.progress, 0.0001f)
        coordinator.updateProgress(1.8f)
        assertEquals(1f, coordinator.progress, 0.0001f)
        coordinator.updateProgress(Float.NaN)
        assertEquals(1f, coordinator.progress, 0.0001f)

        coordinator.finish()
        assertFalse(coordinator.isAnimating)
        assertEquals(0f, coordinator.progress, 0.0001f)

        // Next turn allowed after finish
        assertTrue(coordinator.tryStart(PageTurnDirection.BACKWARD, fromPageIndex = 3, toPageIndex = 2))
        coordinator.cancel()
        assertFalse(coordinator.isAnimating)
    }

    @Test
    fun coordinatorReplaceStartPreemptsInFlightTurnWithoutDeadlocking() {
        val coordinator = PageTurnCoordinator()
        assertTrue(coordinator.tryStart(PageTurnDirection.FORWARD, fromPageIndex = 0, toPageIndex = 1))
        coordinator.updateProgress(0.6f)

        // Rapid consecutive tap preempts instead of dropping or getting stuck
        coordinator.replaceStart(PageTurnDirection.FORWARD, fromPageIndex = 1, toPageIndex = 2)
        assertTrue(coordinator.isAnimating)
        assertEquals(1, coordinator.fromPageIndex)
        assertEquals(2, coordinator.toPageIndex)
        assertEquals(0f, coordinator.progress, 0.0001f)

        // Reversing direction immediately also works cleanly
        coordinator.replaceStart(PageTurnDirection.BACKWARD, fromPageIndex = 2, toPageIndex = 1)
        assertEquals(PageTurnDirection.BACKWARD, coordinator.direction)
        assertEquals(2, coordinator.fromPageIndex)
        assertEquals(1, coordinator.toPageIndex)

        coordinator.finish()
        assertFalse(coordinator.isAnimating)
    }

    @Test
    fun dragCommitThresholdHandlesDistanceVelocityAndInvalidValues() {
        assertFalse(PageTurnCoordinator.shouldCommitDragTurn(0.10f))
        assertTrue(PageTurnCoordinator.shouldCommitDragTurn(0.30f))
        assertTrue(PageTurnCoordinator.shouldCommitDragTurn(0.12f, velocityPxPerSec = 900f))
        assertFalse(PageTurnCoordinator.shouldCommitDragTurn(0.02f, velocityPxPerSec = 900f))
        assertFalse(PageTurnCoordinator.shouldCommitDragTurn(Float.NaN))
    }

    @Test
    fun flip3DMathProducesDirectionalRotationShadingAndVisibility() {
        assertEquals(0f, PageTurnMath.flipRotationDegrees(0f, PageTurnDirection.FORWARD), 0.001f)
        assertEquals(-95f, PageTurnMath.flipRotationDegrees(1f, PageTurnDirection.FORWARD), 0.001f)
        assertEquals(95f, PageTurnMath.flipRotationDegrees(1f, PageTurnDirection.BACKWARD), 0.001f)

        assertTrue(PageTurnMath.isOutgoingFrontVisible(-45f))
        assertTrue(PageTurnMath.isOutgoingFrontVisible(89f))
        assertFalse(PageTurnMath.isOutgoingFrontVisible(-91f))
        assertFalse(PageTurnMath.isOutgoingFrontVisible(95f))

        assertEquals(0f, PageTurnMath.flipShadeAlpha(0f), 0.001f)
        assertTrue(PageTurnMath.flipShadeAlpha(0.8f) > PageTurnMath.flipShadeAlpha(0.2f))
        assertTrue(PageTurnMath.flipUnderlyingShadowAlpha(0f) > PageTurnMath.flipUnderlyingShadowAlpha(1f))
    }

    @Test
    fun pageCurlMathProducesCylindricalFoldEnvelopeAndCurvedVertices() {
        val width = 1000f
        val height = 1400f

        assertEquals(1000f, PageTurnMath.curlFoldX(0f, width, PageTurnDirection.FORWARD), 0.1f)
        assertEquals(500f, PageTurnMath.curlFoldX(0.5f, width, PageTurnDirection.FORWARD), 0.1f)
        assertEquals(0f, PageTurnMath.curlFoldX(1f, width, PageTurnDirection.FORWARD), 0.1f)

        assertEquals(0f, PageTurnMath.curlFoldX(0f, width, PageTurnDirection.BACKWARD), 0.1f)
        assertEquals(500f, PageTurnMath.curlFoldX(0.5f, width, PageTurnDirection.BACKWARD), 0.1f)
        assertEquals(1000f, PageTurnMath.curlFoldX(1f, width, PageTurnDirection.BACKWARD), 0.1f)

        // Cylinder swells mid-turn and flattens at both endpoints
        assertEquals(0f, PageTurnMath.curlCylinderRadius(0f, width), 0.1f)
        assertTrue(PageTurnMath.curlCylinderRadius(0.5f, width) > 50f)
        assertEquals(0f, PageTurnMath.curlCylinderRadius(1f, width), 0.1f)

        // Mesh vertices before the fold stay flat; past the fold curve inward with perspective lift
        val (flatX, flatY) = PageTurnMath.curlMeshVertex(0.2f, 0f, width, height, 0.5f, PageTurnDirection.FORWARD)
        assertEquals(200f, flatX, 0.1f)
        assertEquals(0f, flatY, 0.1f)

        val (curledX, curledY) = PageTurnMath.curlMeshVertex(0.9f, 0f, width, height, 0.5f, PageTurnDirection.FORWARD)
        assertTrue(curledX.isFinite() && curledY.isFinite())
        assertTrue("Expected vertex past fold to curve back left of flat x=900", curledX < 850f)

        assertEquals(0f, PageTurnMath.curlCastShadowAlpha(0f), 0.001f)
        assertTrue(PageTurnMath.curlCastShadowAlpha(0.5f) > 0.3f)
        assertEquals(0f, PageTurnMath.curlCrestHighlightAlpha(1f), 0.001f)
    }

    @Test
    fun easingAndDurationPreferenceFallbackWorkCleanly() {
        assertEquals(0f, PageTurnMath.easeInOutCubic(0f), 0.0001f)
        assertEquals(0.5f, PageTurnMath.easeInOutCubic(0.5f), 0.0001f)
        assertEquals(1f, PageTurnMath.easeInOutCubic(1f), 0.0001f)

        assertEquals(PageTurnDuration.FAST, AppPreferences.enumOrDefault("FAST", PageTurnDuration.NORMAL))
        assertEquals(PageTurnDuration.SLOW, AppPreferences.enumOrDefault("SLOW", PageTurnDuration.NORMAL))
        assertEquals(PageTurnDuration.NORMAL, AppPreferences.enumOrDefault("INVALID", PageTurnDuration.NORMAL))
    }

    @Test
    fun pdfTransitionPolicyAndBadgeLabelsMatchScrollModeAndReducedMotion() {
        val curlHorizontal = PdfTransitionPolicy.resolve(
            style = PageTransitionStyle.PAGE_CURL,
            reducedMotion = false,
            scrollMode = ReaderScrollMode.HORIZONTAL
        )
        assertEquals(EffectivePageTransition.PAGE_CURL, curlHorizontal.effective)
        assertFalse(curlHorizontal.isFallback)
        assertEquals(
            "Paged · Page curl",
            PageTurnPolicy.formatBadgeLabel(
                scrollMode = ReaderScrollMode.HORIZONTAL,
                requested = curlHorizontal.requested,
                effective = curlHorizontal.effective,
                isFallback = curlHorizontal.isFallback,
                reducedMotion = false
            )
        )

        val flipHorizontal = PdfTransitionPolicy.resolve(
            style = PageTransitionStyle.FLIP_3D,
            reducedMotion = false,
            scrollMode = ReaderScrollMode.HORIZONTAL
        )
        assertEquals(EffectivePageTransition.FLIP_3D, flipHorizontal.effective)
        assertFalse(flipHorizontal.isFallback)
        assertEquals(
            "Paged · 3D flip",
            PageTurnPolicy.formatBadgeLabel(
                scrollMode = ReaderScrollMode.HORIZONTAL,
                requested = flipHorizontal.requested,
                effective = flipHorizontal.effective,
                isFallback = flipHorizontal.isFallback,
                reducedMotion = false
            )
        )

        // Vertical scroll mode must report fallback to Slide rather than Page curl / 3D flip
        val curlVertical = PdfTransitionPolicy.resolve(
            style = PageTransitionStyle.PAGE_CURL,
            reducedMotion = false,
            scrollMode = ReaderScrollMode.VERTICAL
        )
        assertEquals(EffectivePageTransition.SLIDE, curlVertical.effective)
        assertTrue(curlVertical.isFallback)
        assertEquals(
            "Scroll · Page curl → Slide",
            PageTurnPolicy.formatBadgeLabel(
                scrollMode = ReaderScrollMode.VERTICAL,
                requested = curlVertical.requested,
                effective = curlVertical.effective,
                isFallback = curlVertical.isFallback,
                reducedMotion = false
            )
        )

        // Reduced motion overrides every animated style to Instant across PDF and EPUB
        for (style in PageTransitionStyle.entries) {
            for (format in PageTurnFormat.entries) {
                val resolved = PageTurnPolicy.resolve(
                    style = style,
                    duration = PageTurnDuration.SLOW,
                    scrollMode = ReaderScrollMode.HORIZONTAL,
                    reducedMotion = true,
                    format = format
                )
                assertEquals(EffectivePageTransition.INSTANT, resolved.effective)
                assertEquals(0, resolved.durationMs)
            }
        }
        assertEquals(
            "Paged · Instant (reduced motion)",
            PageTurnPolicy.formatBadgeLabel(
                scrollMode = ReaderScrollMode.HORIZONTAL,
                requested = PageTransitionStyle.PAGE_CURL,
                effective = EffectivePageTransition.INSTANT,
                isFallback = false,
                reducedMotion = true
            )
        )
        assertEquals(
            "Paged · Instant",
            PageTurnPolicy.formatBadgeLabel(
                scrollMode = ReaderScrollMode.HORIZONTAL,
                requested = PageTransitionStyle.INSTANT,
                effective = EffectivePageTransition.INSTANT,
                isFallback = false,
                reducedMotion = true
            )
        )
    }

    @Test
    fun allFourTransitionStylesRoundTripThroughPreferenceEnumMapping() {
        for (style in PageTransitionStyle.entries) {
            assertEquals(style, AppPreferences.enumOrDefault(style.name, PageTransitionStyle.SLIDE))
        }
        assertEquals(PageTransitionStyle.SLIDE, AppPreferences.enumOrDefault("UNKNOWN_STYLE", PageTransitionStyle.SLIDE))
    }
}
