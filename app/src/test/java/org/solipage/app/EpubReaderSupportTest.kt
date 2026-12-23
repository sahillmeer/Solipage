package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.data.epub.EpubFragmentLifecyclePolicy
import org.solipage.app.data.epub.EpubPreferenceMapper
import org.solipage.app.data.epub.EpubProgressTracker
import org.solipage.app.data.pdf.ReaderScrollMode
import org.solipage.app.domain.ReaderSurfaceTone

class EpubReaderSupportTest {

    private val loc1 = """{"href":"text/ch1.xhtml","type":"application/xhtml+xml","locations":{"totalProgression":0.1}}"""
    private val loc2 = """{"href":"text/ch2.xhtml","type":"application/xhtml+xml","locations":{"totalProgression":0.35}}"""
    private val loc3 = """{"href":"text/ch3.xhtml","type":"application/xhtml+xml","locations":{"totalProgression":0.6}}"""

    @Test
    fun progressTrackerThrottlesAndValidatesWithoutFabricating() {
        val tracker = EpubProgressTracker(minIntervalMillis = 800L)
        tracker.seed(loc1, 0.1f)

        // Duplicate locator never writes
        assertFalse(tracker.shouldPersist(loc1, 0.1f, nowMillis = 1000L))
        assertFalse(tracker.shouldPersist(loc1, 0.1f, nowMillis = 1000L, force = true))

        // Invalid JSON or out-of-range progression rejected
        assertFalse(tracker.shouldPersist("bad-json", 0.2f, nowMillis = 1000L, force = true))
        assertFalse(tracker.shouldPersist(loc2, -0.1f, nowMillis = 1000L, force = true))
        assertFalse(tracker.shouldPersist(loc2, 1.2f, nowMillis = 1000L, force = true))
        assertFalse(tracker.shouldPersist(loc2, Float.NaN, nowMillis = 1000L, force = true))

        // Valid change with null progression (when unavailable) IS allowed without fabricating
        assertTrue(tracker.shouldPersist(loc2, null, nowMillis = 1000L))
        tracker.markPersisted(loc2, null, nowMillis = 1000L)

        // Rapid subsequent change suppressed within throttle window unless forced
        assertFalse(tracker.shouldPersist(loc3, 0.6f, nowMillis = 1400L))
        assertTrue(tracker.shouldPersist(loc3, 0.6f, nowMillis = 1400L, force = true))

        // After throttle window elapses, normal persistence resumes
        assertTrue(tracker.shouldPersist(loc3, 0.6f, nowMillis = 1900L))
    }

    @Test
    fun fragmentTagIsDeterministicAndUniquePerDocument() {
        val t1a = EpubFragmentLifecyclePolicy.tagForDocument(42L)
        val t1b = EpubFragmentLifecyclePolicy.tagForDocument(42L)
        val t2 = EpubFragmentLifecyclePolicy.tagForDocument(43L)
        assertEquals(t1a, t1b)
        assertTrue(t1a != t2)
    }

    @Test
    fun mapsSolipageTonesAndScrollModesForEpub() {
        val paperPaged = EpubPreferenceMapper.mapToSpec(ReaderSurfaceTone.PAPER, ReaderScrollMode.HORIZONTAL)
        assertFalse(paperPaged.isDark)
        assertFalse(paperPaged.scroll)
        assertEquals(ReaderSurfaceTone.PAPER.backgroundHex.toInt(), paperPaged.backgroundColorInt)
        assertEquals(ReaderSurfaceTone.PAPER.inkHex.toInt(), paperPaged.textColorInt)

        val slateScroll = EpubPreferenceMapper.mapToSpec(ReaderSurfaceTone.SLATE, ReaderScrollMode.VERTICAL)
        assertTrue(slateScroll.isDark)
        assertTrue(slateScroll.scroll)
        assertEquals(ReaderSurfaceTone.SLATE.backgroundHex.toInt(), slateScroll.backgroundColorInt)
        assertEquals(ReaderSurfaceTone.SLATE.inkHex.toInt(), slateScroll.textColorInt)
    }

    @Test
    fun formatsProgressPercentOnlyForValidValues() {
        assertEquals("0%", EpubPreferenceMapper.formatProgressPercent(0f))
        assertEquals("42%", EpubPreferenceMapper.formatProgressPercent(0.424f))
        assertEquals("100%", EpubPreferenceMapper.formatProgressPercent(1f))
        assertNull(EpubPreferenceMapper.formatProgressPercent(null))
        assertNull(EpubPreferenceMapper.formatProgressPercent(-0.01f))
        assertNull(EpubPreferenceMapper.formatProgressPercent(1.5f))
        assertNull(EpubPreferenceMapper.formatProgressPercent(Float.NaN))
    }
}
