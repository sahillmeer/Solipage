package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.data.pdf.EffectivePageTransition
import org.solipage.app.data.pdf.PdfBitmapLruCache
import org.solipage.app.data.pdf.PdfCacheKey
import org.solipage.app.data.pdf.PdfHeaderInspector
import org.solipage.app.data.pdf.PdfPageSize
import org.solipage.app.data.pdf.PdfTransitionPolicy
import org.solipage.app.data.pdf.ReaderNavigationMath
import org.solipage.app.data.pdf.ReaderScrollMode
import org.solipage.app.data.pdf.ReadingProgressTracker
import org.solipage.app.data.prefs.AppPreferences
import org.solipage.app.domain.PageTransitionStyle

class PdfEngineLogicTest {

    @Test
    fun validatesPdfFixtureSignaturesAndRejectsInvalidBytes() {
        val validThreePage = TestPdfFixtures.buildMinimalPdf(pageCount = 3)
        val validText = validThreePage.decodeToString()
        assertTrue(PdfHeaderInspector.hasPdfSignature(validThreePage))
        assertTrue(validText.contains("/Count 3"))
        assertTrue(validText.contains("%%EOF"))
        assertFalse(PdfHeaderInspector.looksEncrypted(validThreePage))

        val encrypted = TestPdfFixtures.buildEncryptedMarkerPdf()
        assertTrue(PdfHeaderInspector.hasPdfSignature(encrypted))
        assertTrue(PdfHeaderInspector.looksEncrypted(encrypted))

        val invalid = TestPdfFixtures.buildInvalidBytes()
        assertFalse(PdfHeaderInspector.hasPdfSignature(invalid))
        assertFalse(PdfHeaderInspector.hasPdfSignature(ByteArray(0)))
    }

    @Test
    fun computesAspectRatioPreservingBoundedBitmapSizes() {
        val letter = PdfPageSize(612, 792)
        val (w, h) = letter.targetBitmapSize(viewportWidthPx = 1080, zoomFactor = 1f)
        assertEquals(1080, w)
        assertEquals(letter.aspectRatio, w.toFloat() / h.toFloat(), 0.02f)

        // High zoom caps longest edge at maxDimensionPx to protect memory on modest devices
        val (zw, zh) = letter.targetBitmapSize(viewportWidthPx = 1440, zoomFactor = 2.5f, maxDimensionPx = 2200)
        assertTrue(zw <= 2200 && zh <= 2200)
        assertEquals(letter.aspectRatio, zw.toFloat() / zh.toFloat(), 0.02f)

        // Landscape document preserves wide aspect ratio
        val landscape = PdfPageSize(842, 595)
        val (lw, lh) = landscape.targetBitmapSize(viewportWidthPx = 1000)
        assertTrue(lw > lh)
    }

    @Test
    fun lruCacheEvictsOldestEntriesAndCleansUpOnClear() {
        val evicted = mutableListOf<Int>()
        val cache = PdfBitmapLruCache<ByteArray>(
            maxBytes = 100L,
            sizeOf = { it.size.toLong() },
            onEvict = { key, _ -> evicted.add(key.pageIndex) }
        )

        val k0 = PdfCacheKey(0, 1024)
        val k1 = PdfCacheKey(1, 1024)
        val k2 = PdfCacheKey(2, 1024)

        cache.put(k0, ByteArray(40))
        cache.put(k1, ByteArray(40))
        assertEquals(80L, cache.sizeBytes())

        // Touch page 0 so page 1 becomes least-recently-used
        assertNotNull(cache.get(k0))

        // Inserting 40 bytes evicts page 1 (LRU), keeping pages 0 and 2
        cache.put(k2, ByteArray(40))
        assertNull(cache.get(k1))
        assertNotNull(cache.get(k0))
        assertNotNull(cache.get(k2))
        assertEquals(listOf(1), evicted)

        // Clear releases everything and reports evictions
        cache.clear()
        assertEquals(0, cache.entryCount())
        assertEquals(0L, cache.sizeBytes())
        assertTrue(evicted.containsAll(listOf(0, 1, 2)))
    }

    @Test
    fun lruCacheRejectsOversizedSingleEntry() {
        var evictedCount = 0
        val cache = PdfBitmapLruCache<ByteArray>(
            maxBytes = 50L,
            sizeOf = { it.size.toLong() },
            onEvict = { _, _ -> evictedCount++ }
        )
        cache.put(PdfCacheKey(0, 2048), ByteArray(80))
        assertEquals(0, cache.entryCount())
        assertEquals(1, evictedCount)
    }

    @Test
    fun cacheKeyBucketsWidthsToAvoidThrashing() {
        val a = PdfCacheKey.from(2, 1000)
        val b = PdfCacheKey.from(2, 1020)
        assertEquals(a, b)
    }

    @Test
    fun handlesPageNavigationAndJumpValidation() {
        assertEquals(0, ReaderNavigationMath.clampPageIndex(-5, 10))
        assertEquals(9, ReaderNavigationMath.clampPageIndex(42, 10))
        assertEquals(1, ReaderNavigationMath.nextPageIndex(0, 10))
        assertEquals(9, ReaderNavigationMath.nextPageIndex(9, 10))
        assertEquals(0, ReaderNavigationMath.previousPageIndex(0, 10))
        assertEquals(4, ReaderNavigationMath.previousPageIndex(5, 10))
        assertEquals(1, ReaderNavigationMath.zeroBasedToOneBased(0, 10))
        assertEquals(9, ReaderNavigationMath.oneBasedToZeroBased(10, 10))

        assertEquals(5, ReaderNavigationMath.parsePageJumpInput(" 5 ", 10))
        assertNull(ReaderNavigationMath.parsePageJumpInput("0", 10))
        assertNull(ReaderNavigationMath.parsePageJumpInput("11", 10))
        assertNull(ReaderNavigationMath.parsePageJumpInput("abc", 10))
    }

    @Test
    fun handlesZoomAndPanClamping() {
        assertEquals(1f, ReaderNavigationMath.clampZoom(0.4f), 0.0001f)
        assertEquals(4f, ReaderNavigationMath.clampZoom(9f), 0.0001f)
        assertEquals(ReaderNavigationMath.DOUBLE_TAP_ZOOM, ReaderNavigationMath.toggleDoubleTapZoom(1f), 0.0001f)
        assertEquals(1f, ReaderNavigationMath.toggleDoubleTapZoom(2.2f), 0.0001f)

        // At 1x zoom, panning is strictly zero
        assertEquals(0f, ReaderNavigationMath.clampPanOffset(120f, 1000f, 1f), 0.0001f)
        // At 2x zoom over 1000px content, max pan is +/-500px
        assertEquals(500f, ReaderNavigationMath.clampPanOffset(900f, 1000f, 2f), 0.0001f)
        assertEquals(-500f, ReaderNavigationMath.clampPanOffset(-900f, 1000f, 2f), 0.0001f)
    }

    @Test
    fun throttlesReadingProgressWritesWithoutDroppingForcedFlushes() {
        val tracker = ReadingProgressTracker(minIntervalMillis = 800L)
        tracker.seed(initialPage = 1, initialTotal = 20)

        // Unchanged page never writes
        assertFalse(tracker.shouldPersist(page = 1, totalPages = 20, nowMillis = 1000L))
        assertFalse(tracker.shouldPersist(page = 1, totalPages = 20, nowMillis = 1000L, force = true))

        // First change writes
        assertTrue(tracker.shouldPersist(page = 2, totalPages = 20, nowMillis = 1000L))
        tracker.markPersisted(page = 2, totalPages = 20, nowMillis = 1000L)

        // Rapid subsequent change within throttle window is suppressed unless forced
        assertFalse(tracker.shouldPersist(page = 3, totalPages = 20, nowMillis = 1300L))
        assertTrue(tracker.shouldPersist(page = 3, totalPages = 20, nowMillis = 1300L, force = true))

        // After throttle interval elapses, normal persistence resumes
        assertTrue(tracker.shouldPersist(page = 4, totalPages = 20, nowMillis = 1900L))
    }

    @Test
    fun mapsTransitionPreferencesAcrossAllFourSupportedModesAndReducedMotion() {
        val instant = PdfTransitionPolicy.resolve(PageTransitionStyle.INSTANT, reducedMotion = false)
        assertEquals(EffectivePageTransition.INSTANT, instant.effective)
        assertFalse(instant.isFallback)

        val slide = PdfTransitionPolicy.resolve(PageTransitionStyle.SLIDE, reducedMotion = false)
        assertEquals(EffectivePageTransition.SLIDE, slide.effective)
        assertFalse(slide.isFallback)

        val curl = PdfTransitionPolicy.resolve(PageTransitionStyle.PAGE_CURL, reducedMotion = false)
        assertEquals(EffectivePageTransition.PAGE_CURL, curl.effective)
        assertFalse(curl.isFallback)

        val flip = PdfTransitionPolicy.resolve(PageTransitionStyle.FLIP_3D, reducedMotion = false)
        assertEquals(EffectivePageTransition.FLIP_3D, flip.effective)
        assertFalse(flip.isFallback)

        // Reduced motion overrides everything to INSTANT
        val reduced = PdfTransitionPolicy.resolve(PageTransitionStyle.PAGE_CURL, reducedMotion = true)
        assertEquals(EffectivePageTransition.INSTANT, reduced.effective)
        assertFalse(reduced.isFallback)
    }

    @Test
    fun scrollModePreferenceFallsBackSafely() {
        assertEquals(ReaderScrollMode.VERTICAL, AppPreferences.enumOrDefault("VERTICAL", ReaderScrollMode.HORIZONTAL))
        assertEquals(ReaderScrollMode.HORIZONTAL, AppPreferences.enumOrDefault("BOGUS", ReaderScrollMode.HORIZONTAL))
    }
}
