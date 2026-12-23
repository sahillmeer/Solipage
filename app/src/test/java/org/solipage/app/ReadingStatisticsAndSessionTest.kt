package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.data.db.SolipageDatabase
import org.solipage.app.data.stats.ReadingSessionTracker
import org.solipage.app.domain.ActivityDateRange
import org.solipage.app.domain.ActivityViewMode
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.DocumentItem
import org.solipage.app.domain.MostReadSortOption
import org.solipage.app.domain.ReadingSessionItem
import org.solipage.app.domain.ReadingStatisticsAggregator
import java.time.LocalDate
import java.time.ZoneId

class ReadingStatisticsAndSessionTest {

    private val utc = ZoneId.of("UTC")

    private fun epochAt(date: LocalDate, hour: Int = 12): Long {
        return date.atTime(hour, 0).atZone(utc).toInstant().toEpochMilli()
    }

    private fun doc(
        id: Long,
        title: String,
        format: DocumentFormat,
        lastPage: Int = 1,
        totalPages: Int? = null,
        progression: Float? = null,
        lastOpened: Long? = null
    ) = DocumentItem(
        id = id,
        contentUri = "content://test/$id",
        title = title,
        fileName = "doc_$id",
        format = format,
        mimeType = if (format == DocumentFormat.PDF) "application/pdf" else "application/epub+zip",
        sizeBytes = 1024L,
        addedAtMillis = 1_000L,
        lastOpenedAtMillis = lastOpened,
        lastPage = lastPage,
        totalPages = totalPages,
        readingProgression = progression
    )

    @Test
    fun trackerExcludesBackgroundTimeAndPreventsDuplicateSessions() {
        val tracker = ReadingSessionTracker(minPersistSeconds = 3L)

        // Start PDF session at t=0 on page 5
        assertTrue(tracker.start(documentId = 1L, format = DocumentFormat.PDF, nowMillis = 1_000L, initialPage = 5))
        // Duplicate start while running must be rejected
        assertFalse(tracker.start(documentId = 2L, format = DocumentFormat.EPUB, nowMillis = 2_000L))

        tracker.recordPage(6)
        tracker.recordPage(7)
        tracker.recordPage(6) // revisiting page 6 must not inflate distinct pagesRead

        // Read 10s, pause (background for 600s!)
        val paused = tracker.pause(nowMillis = 11_000L)
        assertNotNull(paused)
        assertTrue(paused!!.isActive)
        assertEquals(10L, paused.durationSeconds)
        assertEquals(3, paused.pagesRead)

        // Duplicate start while paused must also be rejected
        assertFalse(tracker.start(documentId = 3L, format = DocumentFormat.PDF, nowMillis = 50_000L))

        // Resume after 10 minutes in background, read 20 more seconds
        assertTrue(tracker.resume(nowMillis = 611_000L))
        // Duplicate resume while running is a no-op
        assertFalse(tracker.resume(nowMillis = 612_000L))

        val ended = tracker.end(nowMillis = 631_000L)
        assertNotNull(ended)
        assertFalse(ended!!.isActive)
        assertEquals(30L, ended.durationSeconds) // 10s + 20s; 600s background ignored!
        assertEquals(5, ended.startPage)
        assertEquals(6, ended.endPage)
        assertEquals(3, ended.pagesRead)

        // Second end is a no-op
        assertNull(tracker.end(nowMillis = 640_000L))
    }

    @Test
    fun trackerTracksEpubProgressionDeltaAndHandlesMicroSessionsAndClockRegression() {
        val epubTracker = ReadingSessionTracker(minPersistSeconds = 3L)
        assertTrue(
            epubTracker.start(
                documentId = 2L,
                format = DocumentFormat.EPUB,
                nowMillis = 10_000L,
                initialProgression = 0.20f
            )
        )
        epubTracker.recordProgression(0.35f)
        epubTracker.recordProgression(0.28f) // stepping back keeps maxProgression at 0.35
        epubTracker.recordProgression(Float.NaN) // invalid ignored

        val checkpoint = epubTracker.checkpoint(nowMillis = 25_000L)
        assertNotNull(checkpoint)
        assertTrue(checkpoint!!.isActive)
        assertEquals(15L, checkpoint.durationSeconds)
        assertEquals(0.15f, checkpoint.progressionDelta!!, 0.001f)

        // Clock moves backwards -> elapsed clamped to 0s (< 3s threshold -> null, never negative)
        val ended = epubTracker.end(nowMillis = 5_000L)
        assertNull(ended)
    }

    @Test
    fun trackerFiltersVeryShortSessionsUnderMinimumThreshold() {
        val tracker = ReadingSessionTracker(minPersistSeconds = 3L)
        tracker.start(documentId = 1L, format = DocumentFormat.PDF, nowMillis = 1_000L, initialPage = 1)
        assertNull(tracker.end(nowMillis = 2_500L)) // 1.5s < 3s
    }

    @Test
    fun trackerCheckpointPreservesDataForProcessDeathRecovery() {
        val tracker = ReadingSessionTracker(minPersistSeconds = 3L)
        tracker.start(documentId = 7L, format = DocumentFormat.PDF, nowMillis = 1_000L, initialPage = 12)
        tracker.recordPage(13)
        val snap = tracker.checkpoint(nowMillis = 46_000L)
        assertNotNull(snap)
        assertTrue(snap!!.isActive)
        assertEquals(45L, snap.durationSeconds)
        assertEquals(2, snap.pagesRead)
        assertEquals(12, snap.startPage)
        assertEquals(13, snap.endPage)
    }

    @Test
    fun aggregatorComputesDailyWeeklyBreakdownAndPerBookStatsAccurately() {
        val today = LocalDate.of(2026, 12, 19)
        val nowMs = epochAt(today, 18)

        val pdf = doc(1L, "Linear Algebra", DocumentFormat.PDF, lastPage = 42, totalPages = 100, lastOpened = nowMs)
        val epub = doc(2L, "Middlemarch", DocumentFormat.EPUB, progression = 0.55f, lastOpened = nowMs - 86_400_000L)

        val sessions = listOf(
            ReadingSessionItem(
                id = 1L,
                documentId = 1L,
                documentTitle = pdf.title,
                documentFormat = DocumentFormat.PDF,
                startedAtMillis = epochAt(today, 9),
                durationSeconds = 600L,
                endedAtMillis = epochAt(today, 9) + 600_000L,
                pagesRead = 10
            ),
            ReadingSessionItem(
                id = 2L,
                documentId = 1L,
                documentTitle = pdf.title,
                documentFormat = DocumentFormat.PDF,
                startedAtMillis = epochAt(today.minusDays(2), 14),
                durationSeconds = 1200L,
                endedAtMillis = epochAt(today.minusDays(2), 14) + 1_200_000L,
                pagesRead = 15
            ),
            ReadingSessionItem(
                id = 3L,
                documentId = 2L,
                documentTitle = epub.title,
                documentFormat = DocumentFormat.EPUB,
                startedAtMillis = epochAt(today.minusDays(1), 20),
                durationSeconds = 900L,
                endedAtMillis = epochAt(today.minusDays(1), 20) + 900_000L,
                progressionDelta = 0.12f
            ),
            // Older session outside 7-day range
            ReadingSessionItem(
                id = 4L,
                documentId = 2L,
                documentTitle = epub.title,
                documentFormat = DocumentFormat.EPUB,
                startedAtMillis = epochAt(today.minusDays(20), 10),
                durationSeconds = 300L,
                endedAtMillis = epochAt(today.minusDays(20), 10) + 300_000L,
                progressionDelta = 0.05f
            )
        )

        val daily7 = ReadingStatisticsAggregator.aggregate(
            sessions = sessions,
            documents = listOf(pdf, epub),
            viewMode = ActivityViewMode.DAILY,
            dateRange = ActivityDateRange.DAYS_7,
            nowMillis = nowMs,
            zoneId = utc
        )
        assertEquals(2700L, daily7.totalSeconds)
        assertEquals(3, daily7.totalSessions)
        assertEquals(2, daily7.booksOpened)
        assertEquals(900L, daily7.averageSessionSeconds)
        assertEquals(1800L, daily7.pdfSeconds)
        assertEquals(900L, daily7.epubSeconds)
        assertEquals(25, daily7.totalPagesRead)
        assertEquals(0.12f, daily7.totalProgressionDelta, 0.001f)
        assertEquals(7, daily7.buckets.size)
        assertEquals(600L, daily7.buckets.last().totalSeconds)

        // Most read ordering: PDF (1800s) before EPUB (900s)
        assertEquals(listOf(1L, 2L), daily7.mostReadBooks.map { it.documentId })
        assertEquals(900L, daily7.mostReadBooks.first().averageSessionSeconds)
        assertEquals(25, daily7.mostReadBooks.first().totalPagesRead)
        assertEquals(0.42f, daily7.mostReadBooks.first().progressFraction!!, 0.001f)

        // Weekly ALL includes older session
        val weeklyAll = ReadingStatisticsAggregator.aggregate(
            sessions = sessions,
            documents = listOf(pdf, epub),
            viewMode = ActivityViewMode.WEEKLY,
            dateRange = ActivityDateRange.ALL,
            nowMillis = nowMs,
            zoneId = utc
        )
        assertEquals(3000L, weeklyAll.totalSeconds)
        assertEquals(4, weeklyAll.totalSessions)
        assertEquals(1200L, weeklyAll.epubSeconds)
        assertTrue(weeklyAll.buckets.isNotEmpty())
        assertEquals(3000L, weeklyAll.buckets.sumOf { it.totalSeconds })
    }

    @Test
    fun aggregatorHandlesEmptySessionsAndRangeWithNoMatchesCleanly() {
        val today = LocalDate.of(2026, 12, 19)
        val nowMs = epochAt(today, 12)

        val empty = ReadingStatisticsAggregator.aggregate(
            sessions = emptyList(),
            documents = emptyList(),
            viewMode = ActivityViewMode.DAILY,
            dateRange = ActivityDateRange.DAYS_7,
            nowMillis = nowMs,
            zoneId = utc
        )
        assertEquals(0L, empty.totalSeconds)
        assertEquals(0, empty.totalSessions)
        assertEquals(0, empty.booksOpened)
        assertEquals(0L, empty.averageSessionSeconds)
        assertTrue(empty.mostReadBooks.isEmpty())
        assertTrue(empty.formatBreakdown.isEmpty())
        assertEquals(7, empty.buckets.size)

        val oldOnly = listOf(
            ReadingSessionItem(1L, 1L, "Old Book", DocumentFormat.PDF, epochAt(today.minusDays(45)), 300L)
        )
        val noMatch = ReadingStatisticsAggregator.aggregate(
            sessions = oldOnly,
            documents = emptyList(),
            viewMode = ActivityViewMode.DAILY,
            dateRange = ActivityDateRange.DAYS_7,
            nowMillis = nowMs,
            zoneId = utc
        )
        assertEquals(0, noMatch.totalSessions)
        assertEquals(0L, noMatch.totalSeconds)
    }

    @Test
    fun migrationV3ToV4ConstantsAreWellFormed() {
        assertEquals(3, SolipageDatabase.MIGRATION_3_4.startVersion)
        assertEquals(4, SolipageDatabase.MIGRATION_3_4.endVersion)
        assertTrue(SolipageDatabase.SQL_SESSION_ADD_IS_ACTIVE.contains("DEFAULT 0"))
        assertTrue(SolipageDatabase.SQL_CREATE_SESSIONS_INDEX_STARTED.contains("startedAtMillis"))
    }

    @Test
    fun todayFilterAndTimezoneDateBoundariesAreConsistentAcrossAllMetrics() {
        val ny = ZoneId.of("America/New_York") // UTC-5 in December
        // 2026-12-23 10:00 EST -> 15:00 UTC
        val nowMs = LocalDate.of(2026, 12, 23).atTime(10, 0).atZone(ny).toInstant().toEpochMilli()
        // 2026-12-22 23:59:59 EST (yesterday in NY, even though already 2026-12-23 04:59:59 UTC!)
        val yesterdayNyMs = LocalDate.of(2026, 12, 22).atTime(23, 59, 59).atZone(ny).toInstant().toEpochMilli()
        // 2026-12-23 00:01 EST (today in NY)
        val todayNyMs = LocalDate.of(2026, 12, 23).atTime(0, 1).atZone(ny).toInstant().toEpochMilli()

        val sessions = listOf(
            ReadingSessionItem(1L, 1L, "Yesterday NY", DocumentFormat.PDF, yesterdayNyMs, 900L),
            ReadingSessionItem(2L, 2L, "Today NY", DocumentFormat.EPUB, todayNyMs, 1200L)
        )

        val todayStats = ReadingStatisticsAggregator.aggregate(
            sessions = sessions,
            documents = emptyList(),
            viewMode = ActivityViewMode.DAILY,
            dateRange = ActivityDateRange.TODAY,
            nowMillis = nowMs,
            zoneId = ny
        )
        assertEquals(1, todayStats.totalSessions)
        assertEquals(1200L, todayStats.totalSeconds)
        assertEquals(1, todayStats.buckets.size)
        assertEquals("Today", todayStats.chartWindowLabel)
        assertEquals(1200L, todayStats.buckets.single().totalSeconds)
        assertEquals(1, todayStats.bookDistribution.size)
        assertEquals(1f, todayStats.bookDistribution.single().fraction, 0.001f)
        assertEquals(listOf(2L), todayStats.mostReadBooks.map { it.documentId })
    }

    @Test
    fun duplicatePersistedSessionIdsAreDeduplicatedWithoutDroppingZeroIdFixtures() {
        val today = LocalDate.of(2026, 12, 23)
        val nowMs = epochAt(today, 15)
        val sessions = listOf(
            ReadingSessionItem(42L, 1L, "Dup", DocumentFormat.PDF, epochAt(today, 9), 600L),
            ReadingSessionItem(42L, 1L, "Dup", DocumentFormat.PDF, epochAt(today, 9), 600L),
            ReadingSessionItem(0L, 1L, "FixA", DocumentFormat.PDF, epochAt(today, 10), 300L),
            ReadingSessionItem(0L, 1L, "FixB", DocumentFormat.PDF, epochAt(today, 11), 300L)
        )

        val stats = ReadingStatisticsAggregator.aggregate(
            sessions = sessions,
            documents = emptyList(),
            viewMode = ActivityViewMode.DAILY,
            dateRange = ActivityDateRange.TODAY,
            nowMillis = nowMs,
            zoneId = utc
        )
        assertEquals(3, stats.totalSessions)
        assertEquals(1200L, stats.totalSeconds)
    }

    @Test
    fun bookDistributionBuildsExactSlicesHandlesOverflowAndAngleHitTesting() {
        val today = LocalDate.of(2026, 12, 23)
        val nowMs = epochAt(today, 18)

        // 10 distinct books -> mostReadBooks retains ALL 10 (no 6-book cap!),
        // donut distribution keeps top 7 + "Other (3 books)" summing to 360° and 100%
        val sessions = (1L..10L).map { id ->
            ReadingSessionItem(id, id, "Book $id", DocumentFormat.PDF, epochAt(today, 10), id * 100L)
        }
        val stats = ReadingStatisticsAggregator.aggregate(
            sessions = sessions,
            documents = emptyList(),
            viewMode = ActivityViewMode.DAILY,
            dateRange = ActivityDateRange.ALL,
            nowMillis = nowMs,
            zoneId = utc
        )
        assertEquals(10, stats.mostReadBooks.size)
        assertEquals(8, stats.bookDistribution.size)
        assertEquals("Other (3 books)", stats.bookDistribution.last().label)
        assertTrue(stats.bookDistribution.last().isOtherGroup)
        assertEquals(3, stats.bookDistribution.last().groupedBookCount)
        assertEquals(600L, stats.bookDistribution.last().totalSeconds) // 100 + 200 + 300
        assertEquals(360f, stats.bookDistribution.sumOf { it.sweepAngleDeg.toDouble() }.toFloat(), 0.05f)
        assertEquals(1f, stats.bookDistribution.sumOf { it.fraction.toDouble() }.toFloat(), 0.002f)

        // Tap angle hit-testing on 2 equal books (0..180 deg vs 180..360 deg from 12 o'clock)
        val twoEqual = listOf(
            ReadingSessionItem(1L, 1L, "First", DocumentFormat.PDF, epochAt(today, 9), 500L),
            ReadingSessionItem(2L, 2L, "Second", DocumentFormat.EPUB, epochAt(today, 10), 500L)
        )
        val equalStats = ReadingStatisticsAggregator.aggregate(
            sessions = twoEqual,
            documents = emptyList(),
            viewMode = ActivityViewMode.DAILY,
            dateRange = ActivityDateRange.TODAY,
            nowMillis = nowMs,
            zoneId = utc
        )
        assertEquals(equalStats.bookDistribution.first().label, ReadingStatisticsAggregator.findSliceAtAngle(equalStats.bookDistribution, 90f)?.label)
        assertEquals(equalStats.bookDistribution.last().label, ReadingStatisticsAggregator.findSliceAtAngle(equalStats.bookDistribution, 270f)?.label)

        // Zero-duration sessions produce no fabricated slices
        assertTrue(ReadingStatisticsAggregator.buildBookDistribution(emptyList(), 0L).isEmpty())
    }

    @Test
    fun bookDetailAndSortingComputeAccurateMetricsAndRespectRange() {
        val today = LocalDate.of(2026, 12, 23)
        val nowMs = epochAt(today, 20)
        val docs = listOf(
            doc(1L, "Zeta Guide", DocumentFormat.PDF, lastPage = 25, totalPages = 100, lastOpened = epochAt(today, 18)),
            doc(2L, "Alpha Novel", DocumentFormat.EPUB, progression = 0.40f, lastOpened = epochAt(today.minusDays(1), 12))
        )
        val sessions = listOf(
            ReadingSessionItem(1L, 1L, "Zeta Guide", DocumentFormat.PDF, epochAt(today, 9), 300L, pagesRead = 5),
            ReadingSessionItem(2L, 1L, "Zeta Guide", DocumentFormat.PDF, epochAt(today, 14), 1200L, pagesRead = 12),
            ReadingSessionItem(3L, 2L, "Alpha Novel", DocumentFormat.EPUB, epochAt(today, 10), 450L, progressionDelta = 0.08f),
            ReadingSessionItem(4L, 2L, "Alpha Novel", DocumentFormat.EPUB, epochAt(today, 11), 450L, progressionDelta = 0.04f),
            ReadingSessionItem(5L, 2L, "Alpha Novel", DocumentFormat.EPUB, epochAt(today, 12), 450L, progressionDelta = 0.06f),
            ReadingSessionItem(7L, 2L, "Alpha Novel", DocumentFormat.EPUB, epochAt(today, 13), 450L, progressionDelta = 0.02f),
            // Older session excluded when TODAY is active
            ReadingSessionItem(6L, 1L, "Zeta Guide", DocumentFormat.PDF, epochAt(today.minusDays(10), 10), 900L, pagesRead = 8)
        )

        val detailToday = ReadingStatisticsAggregator.buildBookDetail(
            documentId = 1L,
            sessions = sessions,
            documents = docs,
            viewMode = ActivityViewMode.DAILY,
            dateRange = ActivityDateRange.TODAY,
            nowMillis = nowMs,
            zoneId = utc
        )!!
        assertEquals(1500L, detailToday.book.totalSeconds)
        assertEquals(2, detailToday.book.sessionCount)
        assertEquals(750L, detailToday.book.averageSessionSeconds)
        assertEquals(1200L, detailToday.book.longestSessionSeconds)
        assertEquals(17, detailToday.book.totalPagesRead)
        assertEquals(0.25f, detailToday.book.progressFraction!!, 0.001f)
        assertEquals(1, detailToday.buckets.size)

        val allStats = ReadingStatisticsAggregator.aggregate(
            sessions = sessions,
            documents = docs,
            viewMode = ActivityViewMode.DAILY,
            dateRange = ActivityDateRange.ALL,
            nowMillis = nowMs,
            zoneId = utc
        )
        assertEquals(listOf(1L, 2L), ReadingStatisticsAggregator.sortBooks(allStats.mostReadBooks, MostReadSortOption.TIME_DESC).map { it.documentId })
        assertEquals(listOf(2L, 1L), ReadingStatisticsAggregator.sortBooks(allStats.mostReadBooks, MostReadSortOption.SESSIONS_DESC).map { it.documentId })
        assertEquals(listOf(1L, 2L), ReadingStatisticsAggregator.sortBooks(allStats.mostReadBooks, MostReadSortOption.RECENT_DESC).map { it.documentId })
        assertEquals(listOf(2L, 1L), ReadingStatisticsAggregator.sortBooks(allStats.mostReadBooks, MostReadSortOption.TITLE_ASC).map { it.documentId })
    }
}
