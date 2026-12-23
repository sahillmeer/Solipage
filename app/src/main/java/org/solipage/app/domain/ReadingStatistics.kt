package org.solipage.app.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

enum class ActivityViewMode(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly")
}

enum class ActivityDateRange(val label: String, val days: Int?) {
    TODAY("Today", 1),
    DAYS_7("7 days", 7),
    DAYS_30("30 days", 30),
    DAYS_90("90 days", 90),
    ALL("All time", null)
}

enum class MostReadSortOption(val label: String) {
    TIME_DESC("Most time"),
    SESSIONS_DESC("Sessions"),
    RECENT_DESC("Recent"),
    TITLE_ASC("Title")
}

data class ActivityBucket(
    val key: String,
    val label: String,
    val shortLabel: String,
    val rangeStartMillis: Long,
    val rangeEndMillis: Long,
    val totalSeconds: Long,
    val sessionCount: Int,
    val pdfSeconds: Long,
    val epubSeconds: Long
)

data class FormatBreakdownEntry(
    val format: DocumentFormat,
    val totalSeconds: Long,
    val fraction: Float
)

data class BookReadingStats(
    val documentId: Long,
    val title: String,
    val format: DocumentFormat,
    val totalSeconds: Long,
    val sessionCount: Int,
    val lastOpenedAtMillis: Long?,
    val progressFraction: Float?,
    val lastPage: Int?,
    val totalPages: Int?,
    val totalPagesRead: Int,
    val totalProgressionDelta: Float?,
    val averageSessionSeconds: Long,
    val longestSessionSeconds: Long = 0L,
    val fractionOfTotal: Float = 0f
)

data class BookDistributionSlice(
    val key: String,
    val documentId: Long?,
    val label: String,
    val totalSeconds: Long,
    val fraction: Float,
    val startAngleDeg: Float,
    val sweepAngleDeg: Float,
    val isOtherGroup: Boolean = false,
    val groupedBookCount: Int = 1
)

data class BookDetailStats(
    val book: BookReadingStats,
    val sessions: List<ReadingSessionItem>,
    val firstSessionAtMillis: Long?,
    val buckets: List<ActivityBucket>,
    val chartWindowLabel: String
)

data class OverallReadingStats(
    val filteredSessions: List<ReadingSessionItem>,
    val totalSeconds: Long,
    val totalSessions: Int,
    val booksOpened: Int,
    val averageSessionSeconds: Long,
    val pdfSeconds: Long,
    val epubSeconds: Long,
    val otherSeconds: Long,
    val totalPagesRead: Int,
    val totalProgressionDelta: Float,
    val buckets: List<ActivityBucket>,
    val mostReadBooks: List<BookReadingStats>,
    val bookDistribution: List<BookDistributionSlice> = emptyList(),
    val formatBreakdown: List<FormatBreakdownEntry>,
    val chartWindowLabel: String = ""
)

/**
 * Pure-Kotlin aggregation engine turning recorded reading sessions and library metadata
 * into daily/weekly activity buckets, date-range filtered summaries, format breakdowns,
 * and per-book statistics. Strictly descriptive — zero goals or streaks.
 */
object ReadingStatisticsAggregator {

    private val DAY_LABEL_FMT = DateTimeFormatter.ofPattern("d MMM", Locale.ROOT)
    private val SHORT_DAY_FMT = DateTimeFormatter.ofPattern("EEE", Locale.ROOT)
    private val WEEK_LABEL_FMT = DateTimeFormatter.ofPattern("d MMM", Locale.ROOT)

    fun aggregate(
        sessions: List<ReadingSessionItem>,
        documents: List<DocumentItem>,
        viewMode: ActivityViewMode,
        dateRange: ActivityDateRange,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): OverallReadingStats {
        // Deduplicate persisted records with matching positive IDs while keeping JVM test fixtures (id <= 0) intact
        val seenIds = HashSet<Long>()
        val uniqueSessions = sessions.filter { session ->
            if (session.id <= 0L) true else seenIds.add(session.id)
        }

        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val startDateFilter = dateRange.days?.let { days -> today.minusDays((days - 1).toLong()) }
        val startMillisFilter = startDateFilter?.atStartOfDay(zoneId)?.toInstant()?.toEpochMilli()

        val filtered = (if (startMillisFilter != null) {
            uniqueSessions.filter { it.startedAtMillis >= startMillisFilter }
        } else {
            uniqueSessions
        }).sortedByDescending { it.startedAtMillis }

        val totalSeconds = filtered.sumOf { it.durationSeconds.coerceAtLeast(0L) }
        val totalSessions = filtered.size
        val booksOpened = filtered.mapTo(HashSet()) { it.documentId }.size
        val avgSessionSeconds = if (totalSessions > 0) totalSeconds / totalSessions else 0L

        var pdfSeconds = 0L
        var epubSeconds = 0L
        var otherSeconds = 0L
        var totalPagesRead = 0
        var totalProgDelta = 0f

        for (s in filtered) {
            val dur = s.durationSeconds.coerceAtLeast(0L)
            when (s.documentFormat) {
                DocumentFormat.PDF -> {
                    pdfSeconds += dur
                    totalPagesRead += (s.pagesRead ?: 0).coerceAtLeast(0)
                }
                DocumentFormat.EPUB -> {
                    epubSeconds += dur
                    val delta = s.progressionDelta
                    if (delta != null && delta.isFinite() && delta > 0f) {
                        totalProgDelta += delta.coerceAtMost(1f)
                    }
                }
                else -> otherSeconds += dur
            }
        }

        val breakdown = buildFormatBreakdown(pdfSeconds, epubSeconds, otherSeconds, totalSeconds)
        val docMap = documents.associateBy { it.id }

        val mostReadBooks = filtered
            .groupBy { it.documentId }
            .map { (docId, docSessions) ->
                val doc = docMap[docId]
                val first = docSessions.first()
                val docTotal = docSessions.sumOf { it.durationSeconds.coerceAtLeast(0L) }
                val longest = docSessions.maxOfOrNull { it.durationSeconds.coerceAtLeast(0L) } ?: 0L
                val count = docSessions.size
                val format = doc?.format ?: first.documentFormat
                val pagesSum = docSessions.sumOf { (it.pagesRead ?: 0).coerceAtLeast(0) }
                val progSum = docSessions
                    .mapNotNull { it.progressionDelta?.takeIf { d -> d.isFinite() && d >= 0f } }
                    .takeIf { it.isNotEmpty() }
                    ?.sum()
                    ?.coerceAtMost(100f)
                val lastOpened = maxOf(
                    doc?.lastOpenedAtMillis ?: 0L,
                    docSessions.maxOf { it.endedAtMillis ?: it.startedAtMillis }
                ).takeIf { it > 0L }
                val fraction = if (totalSeconds > 0L) {
                    (docTotal.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }

                BookReadingStats(
                    documentId = docId,
                    title = doc?.title ?: first.documentTitle,
                    format = format,
                    totalSeconds = docTotal,
                    sessionCount = count,
                    lastOpenedAtMillis = lastOpened,
                    progressFraction = doc?.progressFraction,
                    lastPage = doc?.lastPage,
                    totalPages = doc?.totalPages,
                    totalPagesRead = pagesSum,
                    totalProgressionDelta = if (format == DocumentFormat.EPUB) progSum else null,
                    averageSessionSeconds = if (count > 0) docTotal / count else 0L,
                    longestSessionSeconds = longest,
                    fractionOfTotal = fraction
                )
            }
            .sortedByDescending { it.totalSeconds }

        val bookDistribution = buildBookDistribution(mostReadBooks, totalSeconds)

        val (buckets, chartWindowLabel) = when (viewMode) {
            ActivityViewMode.DAILY -> buildDailyBuckets(filtered, dateRange, today, zoneId)
            ActivityViewMode.WEEKLY -> buildWeeklyBuckets(filtered, dateRange, today, zoneId)
        }

        return OverallReadingStats(
            filteredSessions = filtered,
            totalSeconds = totalSeconds,
            totalSessions = totalSessions,
            booksOpened = booksOpened,
            averageSessionSeconds = avgSessionSeconds,
            pdfSeconds = pdfSeconds,
            epubSeconds = epubSeconds,
            otherSeconds = otherSeconds,
            totalPagesRead = totalPagesRead,
            totalProgressionDelta = totalProgDelta,
            buckets = buckets,
            mostReadBooks = mostReadBooks,
            bookDistribution = bookDistribution,
            formatBreakdown = breakdown,
            chartWindowLabel = chartWindowLabel
        )
    }

    fun sortBooks(
        books: List<BookReadingStats>,
        sortOption: MostReadSortOption
    ): List<BookReadingStats> = when (sortOption) {
        MostReadSortOption.TIME_DESC -> books.sortedWith(
            compareByDescending<BookReadingStats> { it.totalSeconds }
                .thenBy { it.title.lowercase(Locale.ROOT) }
        )
        MostReadSortOption.SESSIONS_DESC -> books.sortedWith(
            compareByDescending<BookReadingStats> { it.sessionCount }
                .thenByDescending { it.totalSeconds }
        )
        MostReadSortOption.RECENT_DESC -> books.sortedWith(
            compareByDescending<BookReadingStats> { it.lastOpenedAtMillis ?: 0L }
                .thenByDescending { it.totalSeconds }
        )
        MostReadSortOption.TITLE_ASC -> books.sortedWith(
            compareBy<BookReadingStats> { it.title.lowercase(Locale.ROOT) }
                .thenByDescending { it.totalSeconds }
        )
    }

    /**
     * Builds proportional donut/pie chart slices across books.
     * Shows every book individually up to 8 books; beyond that, keeps the top 7 books
     * and groups the remaining tail into an honest "Other (N books)" slice.
     */
    fun buildBookDistribution(
        books: List<BookReadingStats>,
        totalSeconds: Long,
        maxDirectSlices: Int = 8
    ): List<BookDistributionSlice> {
        if (totalSeconds <= 0L) return emptyList()
        val nonZero = books.filter { it.totalSeconds > 0L }.sortedByDescending { it.totalSeconds }
        if (nonZero.isEmpty()) return emptyList()

        val rawItems: List<Triple<String, BookReadingStats?, Pair<Long, Int>>> = if (nonZero.size <= maxDirectSlices) {
            nonZero.map { book -> Triple("book_${book.documentId}", book, book.totalSeconds to 1) }
        } else {
            val headCount = (maxDirectSlices - 1).coerceAtLeast(1)
            val head = nonZero.take(headCount).map { book ->
                Triple("book_${book.documentId}", book, book.totalSeconds to 1)
            }
            val tail = nonZero.drop(headCount)
            val tailSeconds = tail.sumOf { it.totalSeconds }
            head + Triple("other_${tail.size}", null, tailSeconds to tail.size)
        }

        val grandTotal = rawItems.sumOf { it.third.first }.coerceAtLeast(1L)
        var cursorAngle = -90f
        return rawItems.mapIndexed { idx, (key, book, pair) ->
            val (sec, count) = pair
            val fraction = (sec.toFloat() / grandTotal.toFloat()).coerceIn(0f, 1f)
            val sweep = if (idx == rawItems.lastIndex) {
                (270f - cursorAngle).coerceAtLeast(0f)
            } else {
                fraction * 360f
            }
            val slice = BookDistributionSlice(
                key = key,
                documentId = book?.documentId,
                label = book?.title ?: "Other ($count books)",
                totalSeconds = sec,
                fraction = fraction,
                startAngleDeg = cursorAngle,
                sweepAngleDeg = sweep,
                isOtherGroup = book == null,
                groupedBookCount = count
            )
            cursorAngle += sweep
            slice
        }
    }

    /**
     * Resolves which donut slice contains a tap angle (degrees in `[-90, 270)` starting at 12 o'clock).
     */
    fun findSliceAtAngle(
        slices: List<BookDistributionSlice>,
        angleFromTopClockwiseDeg: Float
    ): BookDistributionSlice? {
        if (slices.isEmpty() || !angleFromTopClockwiseDeg.isFinite()) return null
        val normalized = ((angleFromTopClockwiseDeg % 360f) + 360f) % 360f
        val target = normalized - 90f
        return slices.find { slice ->
            target >= slice.startAngleDeg && target < (slice.startAngleDeg + slice.sweepAngleDeg)
        } ?: slices.lastOrNull()
    }

    /**
     * Computes honest per-book statistics and activity buckets scoped to [dateRange] and [viewMode].
     */
    fun buildBookDetail(
        documentId: Long,
        sessions: List<ReadingSessionItem>,
        documents: List<DocumentItem>,
        viewMode: ActivityViewMode,
        dateRange: ActivityDateRange,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): BookDetailStats? {
        val seenIds = HashSet<Long>()
        val bookSessionsAll = sessions.filter { s ->
            s.documentId == documentId && (s.id <= 0L || seenIds.add(s.id))
        }
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val startDateFilter = dateRange.days?.let { days -> today.minusDays((days - 1).toLong()) }
        val startMillisFilter = startDateFilter?.atStartOfDay(zoneId)?.toInstant()?.toEpochMilli()

        val filtered = (if (startMillisFilter != null) {
            bookSessionsAll.filter { it.startedAtMillis >= startMillisFilter }
        } else {
            bookSessionsAll
        }).sortedByDescending { it.startedAtMillis }

        val doc = documents.find { it.id == documentId }
        if (filtered.isEmpty() && doc == null) return null

        val totalSeconds = filtered.sumOf { it.durationSeconds.coerceAtLeast(0L) }
        val longest = filtered.maxOfOrNull { it.durationSeconds.coerceAtLeast(0L) } ?: 0L
        val count = filtered.size
        val format = doc?.format ?: filtered.first().documentFormat
        val pagesSum = filtered.sumOf { (it.pagesRead ?: 0).coerceAtLeast(0) }
        val progSum = filtered
            .mapNotNull { it.progressionDelta?.takeIf { d -> d.isFinite() && d >= 0f } }
            .takeIf { it.isNotEmpty() }
            ?.sum()
            ?.coerceAtMost(100f)
        val lastOpened = maxOf(
            doc?.lastOpenedAtMillis ?: 0L,
            filtered.maxOfOrNull { it.endedAtMillis ?: it.startedAtMillis } ?: 0L
        ).takeIf { it > 0L }

        val bookStats = BookReadingStats(
            documentId = documentId,
            title = doc?.title ?: filtered.first().documentTitle,
            format = format,
            totalSeconds = totalSeconds,
            sessionCount = count,
            lastOpenedAtMillis = lastOpened,
            progressFraction = doc?.progressFraction,
            lastPage = doc?.lastPage,
            totalPages = doc?.totalPages,
            totalPagesRead = pagesSum,
            totalProgressionDelta = if (format == DocumentFormat.EPUB) progSum else null,
            averageSessionSeconds = if (count > 0) totalSeconds / count else 0L,
            longestSessionSeconds = longest,
            fractionOfTotal = if (totalSeconds > 0L) 1f else 0f
        )

        val (buckets, windowLabel) = when (viewMode) {
            ActivityViewMode.DAILY -> buildDailyBuckets(filtered, dateRange, today, zoneId)
            ActivityViewMode.WEEKLY -> buildWeeklyBuckets(filtered, dateRange, today, zoneId)
        }

        return BookDetailStats(
            book = bookStats,
            sessions = filtered,
            firstSessionAtMillis = filtered.minOfOrNull { it.startedAtMillis },
            buckets = buckets,
            chartWindowLabel = windowLabel
        )
    }

    private fun buildFormatBreakdown(
        pdfSeconds: Long,
        epubSeconds: Long,
        otherSeconds: Long,
        totalSeconds: Long
    ): List<FormatBreakdownEntry> {
        if (totalSeconds <= 0L) return emptyList()
        return buildList {
            if (pdfSeconds > 0L) {
                add(FormatBreakdownEntry(DocumentFormat.PDF, pdfSeconds, pdfSeconds.toFloat() / totalSeconds))
            }
            if (epubSeconds > 0L) {
                add(FormatBreakdownEntry(DocumentFormat.EPUB, epubSeconds, epubSeconds.toFloat() / totalSeconds))
            }
            if (otherSeconds > 0L) {
                add(FormatBreakdownEntry(DocumentFormat.OTHER, otherSeconds, otherSeconds.toFloat() / totalSeconds))
            }
        }
    }

    private fun buildDailyBuckets(
        sessions: List<ReadingSessionItem>,
        dateRange: ActivityDateRange,
        today: LocalDate,
        zoneId: ZoneId
    ): Pair<List<ActivityBucket>, String> {
        val (daysToShow, windowLabel) = when (dateRange) {
            ActivityDateRange.TODAY -> 1 to "Today"
            ActivityDateRange.DAYS_7 -> 7 to "Last 7 days"
            ActivityDateRange.DAYS_30 -> 30 to "Last 30 days"
            ActivityDateRange.DAYS_90 -> 14 to "Last 14 of 90 days"
            ActivityDateRange.ALL -> 14 to "Last 14 days"
        }
        val startDate = today.minusDays((daysToShow - 1).toLong())
        val byDate = sessions.groupBy {
            Instant.ofEpochMilli(it.startedAtMillis).atZone(zoneId).toLocalDate()
        }

        val buckets = (0 until daysToShow).map { offset ->
            val date = startDate.plusDays(offset.toLong())
            val daySessions = byDate[date].orEmpty()
            val startMs = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val endMs = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
            val total = daySessions.sumOf { it.durationSeconds.coerceAtLeast(0L) }
            val pdf = daySessions.filter { it.documentFormat == DocumentFormat.PDF }
                .sumOf { it.durationSeconds.coerceAtLeast(0L) }
            val epub = daySessions.filter { it.documentFormat == DocumentFormat.EPUB }
                .sumOf { it.durationSeconds.coerceAtLeast(0L) }

            ActivityBucket(
                key = date.toString(),
                label = date.format(DAY_LABEL_FMT),
                shortLabel = if (daysToShow <= 7) date.format(SHORT_DAY_FMT) else date.dayOfMonth.toString(),
                rangeStartMillis = startMs,
                rangeEndMillis = endMs,
                totalSeconds = total,
                sessionCount = daySessions.size,
                pdfSeconds = pdf,
                epubSeconds = epub
            )
        }
        return buckets to windowLabel
    }

    private fun buildWeeklyBuckets(
        sessions: List<ReadingSessionItem>,
        dateRange: ActivityDateRange,
        today: LocalDate,
        zoneId: ZoneId
    ): Pair<List<ActivityBucket>, String> {
        val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        fun weeksCovering(earliestDate: LocalDate): Int {
            val earliestWeek = earliestDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            return (((currentWeekStart.toEpochDay() - earliestWeek.toEpochDay()) / 7L).toInt() + 1)
                .coerceAtLeast(1)
        }

        val (weeksToShow, windowLabel) = when (dateRange) {
            ActivityDateRange.TODAY -> 1 to "This week (today)"
            ActivityDateRange.DAYS_7 -> {
                val count = weeksCovering(today.minusDays(6))
                count to if (count == 1) "This week (7 days)" else "Last $count weeks (7-day filter)"
            }
            ActivityDateRange.DAYS_30 -> {
                val count = weeksCovering(today.minusDays(29))
                count to "Last $count weeks (30 days)"
            }
            ActivityDateRange.DAYS_90 -> {
                val count = weeksCovering(today.minusDays(89)).coerceAtMost(14)
                count to "Last $count weeks (90 days)"
            }
            ActivityDateRange.ALL -> {
                val oldest = sessions.minOfOrNull { it.startedAtMillis }
                if (oldest == null) {
                    4 to "Last 4 weeks"
                } else {
                    val oldestDate = Instant.ofEpochMilli(oldest).atZone(zoneId).toLocalDate()
                    val span = weeksCovering(oldestDate)
                    val clamped = span.coerceIn(4, 16)
                    clamped to if (span > 16) "Last 16 weeks (all time)" else "Last $clamped weeks"
                }
            }
        }
        val firstWeekStart = currentWeekStart.minusWeeks((weeksToShow - 1).toLong())
        val byWeekStart = sessions.groupBy {
            Instant.ofEpochMilli(it.startedAtMillis).atZone(zoneId).toLocalDate()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }

        val buckets = (0 until weeksToShow).map { idx ->
            val weekStart = firstWeekStart.plusWeeks(idx.toLong())
            val weekEnd = weekStart.plusDays(6)
            val weekSessions = byWeekStart[weekStart].orEmpty()
            val startMs = weekStart.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val endMs = weekEnd.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
            val total = weekSessions.sumOf { it.durationSeconds.coerceAtLeast(0L) }
            val pdf = weekSessions.filter { it.documentFormat == DocumentFormat.PDF }
                .sumOf { it.durationSeconds.coerceAtLeast(0L) }
            val epub = weekSessions.filter { it.documentFormat == DocumentFormat.EPUB }
                .sumOf { it.durationSeconds.coerceAtLeast(0L) }

            ActivityBucket(
                key = "w_$weekStart",
                label = "${weekStart.format(WEEK_LABEL_FMT)} – ${weekEnd.format(WEEK_LABEL_FMT)}",
                shortLabel = weekStart.format(WEEK_LABEL_FMT),
                rangeStartMillis = startMs,
                rangeEndMillis = endMs,
                totalSeconds = total,
                sessionCount = weekSessions.size,
                pdfSeconds = pdf,
                epubSeconds = epub
            )
        }
        return buckets to windowLabel
    }

    fun formatPercent(fraction: Float): String {
        val clamped = fraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        return "${(clamped * 100f).roundToInt()}%"
    }
}
