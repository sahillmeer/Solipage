package org.solipage.app

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.data.pdf.PdfOpenError
import org.solipage.app.data.pdf.PdfRendererDocument
import org.solipage.app.data.prefs.AppPreferences
import org.solipage.app.data.prefs.UserPreferences
import org.solipage.app.data.saf.DocumentImportResult
import org.solipage.app.data.saf.DocumentImporter
import org.solipage.app.data.stats.ReadingSessionCoordinator
import org.solipage.app.data.stats.ReadingSessionSnapshot
import org.solipage.app.data.stats.ReadingSessionStore
import org.solipage.app.data.stats.ReadingSessionTracker
import org.solipage.app.domain.ActivityDateRange
import org.solipage.app.domain.ActivityViewMode
import org.solipage.app.domain.AnimationPreference
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.ReadingSessionItem
import org.solipage.app.domain.ReadingStatisticsAggregator
import java.io.FileNotFoundException
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

class Stage2BugFixesTest {

    private class FakeSessionStore : ReadingSessionStore {
        private var nextId = 1L
        val rows = LinkedHashMap<Long, ReadingSessionSnapshot>()
        val deletedIds = mutableListOf<Long>()

        override suspend fun insertActive(snapshot: ReadingSessionSnapshot): Long {
            val id = nextId++
            rows[id] = snapshot.copy(isActive = true)
            return id
        }

        override suspend fun checkpointActive(sessionId: Long, snapshot: ReadingSessionSnapshot) {
            if (sessionId in rows) {
                rows[sessionId] = snapshot.copy(isActive = true)
            }
        }

        override suspend fun finalize(sessionId: Long, snapshot: ReadingSessionSnapshot) {
            if (sessionId in rows) {
                rows[sessionId] = snapshot.copy(isActive = false)
            }
        }

        override suspend fun delete(sessionId: Long) {
            rows.remove(sessionId)
            deletedIds.add(sessionId)
        }
    }

    private fun snap(
        docId: Long,
        token: Long,
        durationSeconds: Long,
        isActive: Boolean = true,
        format: DocumentFormat = DocumentFormat.PDF
    ) = ReadingSessionSnapshot(
        documentId = docId,
        format = format,
        startedAtMillis = 1_000L,
        endedAtMillis = 1_000L + durationSeconds * 1_000L,
        durationSeconds = durationSeconds,
        startPage = 1,
        endPage = 2,
        pagesRead = 2,
        startProgression = null,
        endProgression = null,
        progressionDelta = null,
        isActive = isActive,
        sessionToken = token
    )

    // --- Fix 1: AnimationPreference.SUBTLE persistence helpers ---

    @Test
    fun animationPreferenceSubtleFullAndOffResolveAndPersistWithoutOverwriting() {
        val initial = UserPreferences()

        val subtle = AppPreferences.applyAnimationPreferenceState(initial, AnimationPreference.SUBTLE)
        assertEquals(AnimationPreference.SUBTLE, subtle.animationPreference)
        assertFalse(subtle.forceReducedMotion)
        assertFalse(AppPreferences.reducedMotionFlagFor(AnimationPreference.SUBTLE))
        assertEquals(
            AnimationPreference.SUBTLE,
            AppPreferences.resolveAnimationPreference(storedAnim = subtle.animationPreference.name, legacyReduced = false)
        )

        val off = AppPreferences.applyAnimationPreferenceState(subtle, AnimationPreference.OFF)
        assertEquals(AnimationPreference.OFF, off.animationPreference)
        assertTrue(off.forceReducedMotion)
        assertTrue(AppPreferences.reducedMotionFlagFor(AnimationPreference.OFF))
        assertEquals(
            AnimationPreference.OFF,
            AppPreferences.resolveAnimationPreference(storedAnim = off.animationPreference.name, legacyReduced = true)
        )

        val full = AppPreferences.applyAnimationPreferenceState(off, AnimationPreference.FULL)
        assertEquals(AnimationPreference.FULL, full.animationPreference)
        assertFalse(full.forceReducedMotion)
        assertEquals(
            AnimationPreference.FULL,
            AppPreferences.resolveAnimationPreference(storedAnim = full.animationPreference.name, legacyReduced = false)
        )

        // Legacy preference migration fallback when new key is absent
        assertEquals(
            AnimationPreference.OFF,
            AppPreferences.resolveAnimationPreference(storedAnim = null, legacyReduced = true)
        )
        assertEquals(
            AnimationPreference.FULL,
            AppPreferences.resolveAnimationPreference(storedAnim = null, legacyReduced = false)
        )
    }

    // --- Fix 2: SAF document import error handling ---

    @Test
    fun safImportHandlesGetTypeFailuresAndRefusesToMisclassifyUnreadableUris() {
        // getType() threw SecurityException, but query() succeeded with real metadata -> succeeds
        val partialOk = DocumentImporter.classifyImport(
            uriString = "content://provider/doc1",
            queriedDisplayName = "Thesis.pdf",
            fallbackDisplayName = "doc1",
            sizeBytes = 2048L,
            querySucceeded = true,
            queryError = null,
            mimeTypeResult = Result.failure(SecurityException("getType denied"))
        )
        assertTrue(partialOk is DocumentImportResult.Success)
        assertEquals(DocumentFormat.PDF, (partialOk as DocumentImportResult.Success).meta.format)
        assertEquals("application/octet-stream", partialOk.meta.mimeType)

        // Both query() and getType() failed -> must return Failure even if filename ends in .pdf
        val unreadable = DocumentImporter.classifyImport(
            uriString = "content://provider/secret.pdf",
            queriedDisplayName = null,
            fallbackDisplayName = "secret.pdf",
            sizeBytes = 0L,
            querySucceeded = false,
            queryError = SecurityException("No permission"),
            mimeTypeResult = Result.failure(SecurityException("No permission"))
        )
        assertTrue(unreadable is DocumentImportResult.Failure)

        // Query failed and getType() returned null -> must return Failure (no fake PDF/EPUB classification)
        val missingMime = DocumentImporter.classifyImport(
            uriString = "content://provider/broken.epub",
            queriedDisplayName = null,
            fallbackDisplayName = "broken.epub",
            sizeBytes = 0L,
            querySucceeded = false,
            queryError = IllegalStateException("Provider crashed"),
            mimeTypeResult = Result.success(null)
        )
        assertTrue(missingMime is DocumentImportResult.Failure)

        // Batch summary feedback messages
        assertEquals("Added 1 document to your library", DocumentImporter.formatBatchImportMessage(1, 0))
        assertEquals("Added 3 documents to your library", DocumentImporter.formatBatchImportMessage(3, 0))
        assertEquals("Added 1 document; 1 could not be imported", DocumentImporter.formatBatchImportMessage(1, 1))
        assertEquals("Added 2 documents; 1 could not be imported", DocumentImporter.formatBatchImportMessage(2, 1))
        assertEquals("Could not import the selected document", DocumentImporter.formatBatchImportMessage(0, 1))
        assertEquals("Could not import 2 selected documents", DocumentImporter.formatBatchImportMessage(0, 2))
    }

    // --- Fix 3: Reading session lifecycle ordering ---

    @Test
    fun sessionCoordinatorPreventsOrphanStartAfterFinishOnRapidOpenClose() = runBlocking {
        val store = FakeSessionStore()
        val coordinator = ReadingSessionCoordinator(store)

        // Finish arrives BEFORE start on a quick open-and-close (< 3s)
        coordinator.finish(snap(docId = 10L, token = 101L, durationSeconds = 1L, isActive = false))
        coordinator.start(snap(docId = 10L, token = 101L, durationSeconds = 0L))
        coordinator.checkpoint(snap(docId = 10L, token = 101L, durationSeconds = 1L))

        assertTrue(store.rows.isEmpty())
    }

    @Test
    fun sessionCoordinatorFinalizesPreviousDocWithCheckpointOnRapidSwitch() = runBlocking {
        val store = FakeSessionStore()
        val coordinator = ReadingSessionCoordinator(store)

        // Open doc 1 (token 1), checkpoint 42s
        coordinator.start(snap(docId = 1L, token = 1L, durationSeconds = 0L))
        coordinator.checkpoint(snap(docId = 1L, token = 1L, durationSeconds = 42L))

        // Switch to doc 2 (token 2) BEFORE doc 1's finish coroutine runs
        coordinator.start(snap(docId = 2L, token = 2L, durationSeconds = 0L))

        // Doc 1 must be finalized (isActive = false) with 42s preserved, NOT deleted!
        assertEquals(2, store.rows.size)
        val doc1Row = store.rows[1L]!!
        assertFalse(doc1Row.isActive)
        assertEquals(42L, doc1Row.durationSeconds)
        assertTrue(store.deletedIds.isEmpty())

        // Doc 2 is now active
        val doc2Row = store.rows[2L]!!
        assertTrue(doc2Row.isActive)

        // Late finish for doc 1 must NOT disturb doc 2
        coordinator.finish(snap(docId = 1L, token = 1L, durationSeconds = 42L, isActive = false))
        assertEquals(2, store.rows.size)
        assertTrue(store.rows[2L]!!.isActive)

        // Normal finish for doc 2 finalizes cleanly
        coordinator.finish(snap(docId = 2L, token = 2L, durationSeconds = 19L, isActive = false))
        assertFalse(store.rows[2L]!!.isActive)
        assertEquals(19L, store.rows[2L]!!.durationSeconds)
    }

    @Test
    fun sessionCoordinatorDeletesShortAbortedSessionsCleanly() = runBlocking {
        val store = FakeSessionStore()
        val coordinator = ReadingSessionCoordinator(store)

        coordinator.start(snap(docId = 5L, token = 55L, durationSeconds = 0L))
        assertEquals(1, store.rows.size)

        coordinator.finish(snap(docId = 5L, token = 55L, durationSeconds = 2L, isActive = false))
        assertTrue(store.rows.isEmpty())
        assertEquals(listOf(1L), store.deletedIds)
    }

    @Test
    fun trackerEndWithDispositionAlwaysIncludesTokenEvenWhenIdle() {
        val tracker = ReadingSessionTracker(minPersistSeconds = 3L, sessionToken = 999L)
        val disposition = tracker.endWithDisposition(nowMillis = 5_000L, fallbackDocumentId = 42L)
        assertEquals(999L, disposition.sessionToken)
        assertEquals(42L, disposition.documentId)
        assertEquals(0L, disposition.durationSeconds)
        assertFalse(disposition.isActive)
    }

    // --- Fix 5: Activity chart bucket alignment ---

    @Test
    fun activityChartBucketsAlignWithDays7WeeklyAndLabelCappedDailyRanges() {
        val utc = ZoneId.of("UTC")
        // Sunday 2026-12-20: last 7 days (Mon 14..Sun 20) sit inside a single ISO week -> 1 bar
        val sunday = LocalDate.of(2026, 12, 20)
        val sundayMs = sunday.atTime(15, 0).atZone(utc).toInstant().toEpochMilli()
        val sessions = listOf(
            ReadingSessionItem(1L, 1L, "Book", DocumentFormat.PDF, sundayMs, 600L)
        )
        val weekly7Sun = ReadingStatisticsAggregator.aggregate(
            sessions = sessions,
            documents = emptyList(),
            viewMode = ActivityViewMode.WEEKLY,
            dateRange = ActivityDateRange.DAYS_7,
            nowMillis = sundayMs,
            zoneId = utc
        )
        assertEquals(1, weekly7Sun.buckets.size)
        assertEquals("This week (7 days)", weekly7Sun.chartWindowLabel)
        assertEquals(600L, weekly7Sun.buckets.single().totalSeconds)

        // Wednesday 2026-12-16: last 7 days span 2 calendar weeks -> 2 bars (no phantom 3rd/4th week)
        val wednesday = LocalDate.of(2026, 12, 16)
        val wedMs = wednesday.atTime(15, 0).atZone(utc).toInstant().toEpochMilli()
        val weekly7Wed = ReadingStatisticsAggregator.aggregate(
            sessions = emptyList(),
            documents = emptyList(),
            viewMode = ActivityViewMode.WEEKLY,
            dateRange = ActivityDateRange.DAYS_7,
            nowMillis = wedMs,
            zoneId = utc
        )
        assertEquals(2, weekly7Wed.buckets.size)
        assertEquals("Last 2 weeks (7-day filter)", weekly7Wed.chartWindowLabel)

        // Capped daily ranges expose explicit window labels
        val daily90 = ReadingStatisticsAggregator.aggregate(
            sessions = emptyList(),
            documents = emptyList(),
            viewMode = ActivityViewMode.DAILY,
            dateRange = ActivityDateRange.DAYS_90,
            nowMillis = sundayMs,
            zoneId = utc
        )
        assertEquals(14, daily90.buckets.size)
        assertEquals("Last 14 of 90 days", daily90.chartWindowLabel)

        val dailyAll = ReadingStatisticsAggregator.aggregate(
            sessions = emptyList(),
            documents = emptyList(),
            viewMode = ActivityViewMode.DAILY,
            dateRange = ActivityDateRange.ALL,
            nowMillis = sundayMs,
            zoneId = utc
        )
        assertEquals(14, dailyAll.buckets.size)
        assertEquals("Last 14 days", dailyAll.chartWindowLabel)
    }

    // --- Fix 6: PDF opening exception mapping & CancellationException propagation ---

    @Test
    fun pdfOpenDescriptorExceptionMappingPreservesSpecificErrorsAndUnexpectedRuntimeErrors() {
        assertEquals(
            PdfOpenError.PermissionDenied,
            PdfRendererDocument.mapOpenDescriptorException(SecurityException("denied"))
        )
        assertEquals(
            PdfOpenError.FileNotFound,
            PdfRendererDocument.mapOpenDescriptorException(FileNotFoundException("gone"))
        )
        assertEquals(
            PdfOpenError.MissingUri,
            PdfRendererDocument.mapOpenDescriptorException(IllegalArgumentException("bad uri"))
        )
        assertTrue(
            PdfRendererDocument.mapOpenDescriptorException(IOException("io")) is PdfOpenError.Unknown
        )
        val unsupported = PdfRendererDocument.mapOpenDescriptorException(UnsupportedOperationException("boom"))
        assertTrue(unsupported is PdfOpenError.Unknown)
        assertEquals("boom", (unsupported as PdfOpenError.Unknown).detail)
    }

    @Test(expected = CancellationException::class)
    fun pdfOpenDescriptorExceptionMappingNeverSwallowsCancellation() {
        PdfRendererDocument.mapOpenDescriptorException(CancellationException("cancelled"))
    }
}
