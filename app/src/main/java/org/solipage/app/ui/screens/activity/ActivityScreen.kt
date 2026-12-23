package org.solipage.app.ui.screens.activity

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.solipage.app.domain.ActivityBucket
import org.solipage.app.domain.ActivityDateRange
import org.solipage.app.domain.ActivityViewMode
import org.solipage.app.domain.BookReadingStats
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.DocumentItem
import org.solipage.app.domain.FormatBreakdownEntry
import org.solipage.app.domain.MostReadSortOption
import org.solipage.app.domain.ReadingSessionItem
import org.solipage.app.domain.ReadingStatisticsAggregator
import org.solipage.app.domain.formatDurationQuietly
import org.solipage.app.ui.components.LiteraryEmptyState
import org.solipage.app.ui.screens.library.FilterPill
import org.solipage.app.ui.theme.SolipageSerif
import org.solipage.app.ui.theme.SolipageTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Calm, descriptive reading statistics and session log.
 * Deliberately excludes streaks, goals, badges, or gamified metrics.
 */
@Composable
fun ActivityScreen(
    sessions: List<ReadingSessionItem>,
    documents: List<DocumentItem>,
    viewMode: ActivityViewMode,
    dateRange: ActivityDateRange,
    onViewModeChange: (ActivityViewMode) -> Unit,
    onDateRangeChange: (ActivityDateRange) -> Unit,
    onOpenDocument: (Long) -> Unit,
    onClearHistory: () -> Unit
) {
    val ext = SolipageTheme.colors
    val reducedMotion = SolipageTheme.isReducedMotion

    val stats = remember(sessions, documents, viewMode, dateRange) {
        ReadingStatisticsAggregator.aggregate(
            sessions = sessions,
            documents = documents,
            viewMode = viewMode,
            dateRange = dateRange
        )
    }

    var selectedBucketKey by remember(viewMode, dateRange) { mutableStateOf<String?>(null) }
    var inspectedBookId by remember { mutableStateOf<Long?>(null) }
    var mostReadSort by remember { mutableStateOf(MostReadSortOption.TIME_DESC) }
    var showAllMostRead by remember(stats.mostReadBooks.size) { mutableStateOf(false) }

    val sortedBooks = remember(stats.mostReadBooks, mostReadSort) {
        ReadingStatisticsAggregator.sortBooks(stats.mostReadBooks, mostReadSort)
    }
    val inspectedDetail = remember(inspectedBookId, sessions, documents, viewMode, dateRange) {
        inspectedBookId?.let { id ->
            ReadingStatisticsAggregator.buildBookDetail(
                documentId = id,
                sessions = sessions,
                documents = documents,
                viewMode = viewMode,
                dateRange = dateRange
            )
        }
    }

    val selectedBucket = remember(stats.buckets, selectedBucketKey) {
        stats.buckets.find { it.key == selectedBucketKey }
            ?: stats.buckets.lastOrNull { it.totalSeconds > 0L }
            ?: stats.buckets.lastOrNull()
    }

    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFormatter = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }
    val groupedByDay = remember(stats.filteredSessions) {
        val formatter = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
        stats.filteredSessions.groupBy { formatter.format(Date(it.startedAtMillis)) }
    }

    val spacing = SolipageTheme.spacing
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = spacing.screenHorizontal,
            end = spacing.screenHorizontal,
            top = spacing.topPadding,
            bottom = 112.dp
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.listGap + 4.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "Activity",
                        style = MaterialTheme.typography.displaySmall,
                        color = ext.inkPrimary
                    )
                    Text(
                        text = "Local reading time and session log",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkTertiary
                    )
                }
                if (sessions.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.inkSecondary
                        )
                    }
                }
            }
        }

        if (sessions.isEmpty()) {
            item {
                LiteraryEmptyState(
                    icon = Icons.Outlined.Schedule,
                    title = "No sessions recorded",
                    description = "When you read a PDF or EPUB, Solipage quietly keeps local session stats here. Background time is excluded, with no goals, streaks, or tracking."
                )
            }
        } else {
            // View mode (Daily / Weekly) and date-range filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActivityViewMode.entries.forEach { mode ->
                            FilterPill(
                                label = mode.label,
                                selected = viewMode == mode,
                                onClick = { onViewModeChange(mode) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ActivityDateRange.entries.forEach { range ->
                            FilterPill(
                                label = range.label,
                                selected = dateRange == range,
                                onClick = { onDateRangeChange(range) }
                            )
                        }
                    }
                }
            }

            if (stats.filteredSessions.isEmpty()) {
                item {
                    LiteraryEmptyState(
                        icon = Icons.Outlined.Schedule,
                        title = "Quiet period",
                        description = "No reading sessions fall within the last ${dateRange.label.lowercase(Locale.ROOT)}.",
                        primaryActionLabel = "Show all time",
                        onPrimaryAction = { onDateRangeChange(ActivityDateRange.ALL) }
                    )
                }
            } else {
                // Overall summary card (2x2 descriptive stats)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.hairlineSubtle)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                StatCell(
                                    value = formatDurationQuietly(stats.totalSeconds),
                                    label = "Total reading time",
                                    modifier = Modifier.weight(1f)
                                )
                                StatCell(
                                    value = "${stats.totalSessions}",
                                    label = if (stats.totalSessions == 1) "Session" else "Sessions",
                                    alignment = Alignment.End,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            HorizontalDivider(color = ext.hairlineSubtle)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                StatCell(
                                    value = "${stats.booksOpened}",
                                    label = if (stats.booksOpened == 1) "Book opened" else "Books opened",
                                    modifier = Modifier.weight(1f)
                                )
                                StatCell(
                                    value = formatDurationQuietly(stats.averageSessionSeconds),
                                    label = "Average session",
                                    alignment = Alignment.End,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Interactive daily / weekly reading activity chart
                item {
                    ActivityChartCard(
                        viewMode = viewMode,
                        chartWindowLabel = stats.chartWindowLabel,
                        buckets = stats.buckets,
                        selectedBucket = selectedBucket,
                        reducedMotion = reducedMotion,
                        onSelectBucket = { bucket -> selectedBucketKey = bucket.key }
                    )
                }

                // Interactive book comparison bar chart (all books accessible)
                if (stats.mostReadBooks.isNotEmpty()) {
                    item(key = "card_book_comparison") {
                        BookComparisonBarChartCard(
                            books = stats.mostReadBooks,
                            reducedMotion = reducedMotion,
                            onInspectBook = { docId -> inspectedBookId = docId }
                        )
                    }
                }

                // Interactive donut chart showing reading-time distribution across books
                if (stats.bookDistribution.isNotEmpty()) {
                    item(key = "card_book_distribution") {
                        BookDistributionDonutCard(
                            slices = stats.bookDistribution,
                            totalSeconds = stats.totalSeconds,
                            reducedMotion = reducedMotion,
                            onInspectBook = { docId -> inspectedBookId = docId }
                        )
                    }
                }

                // Format reading-time breakdown (PDF vs EPUB)
                if (stats.formatBreakdown.isNotEmpty()) {
                    item {
                        FormatBreakdownCard(
                            breakdown = stats.formatBreakdown,
                            totalPagesRead = stats.totalPagesRead,
                            totalProgressionDelta = stats.totalProgressionDelta
                        )
                    }
                }

                // Most-read documents (complete sortable list — no arbitrary 6-book limit)
                if (sortedBooks.isNotEmpty()) {
                    item(key = "header_most_read") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "MOST READ (${sortedBooks.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.inkTertiary
                                )
                            }
                            if (sortedBooks.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MostReadSortOption.entries.forEach { option ->
                                        FilterPill(
                                            label = option.label,
                                            selected = mostReadSort == option,
                                            onClick = { mostReadSort = option }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item(key = "card_most_read") {
                        val defaultLimit = 10
                        val displayedBooks = if (showAllMostRead || sortedBooks.size <= defaultLimit) {
                            sortedBooks
                        } else {
                            sortedBooks.take(defaultLimit)
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.hairlineSubtle)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                displayedBooks.forEachIndexed { idx, book ->
                                    MostReadBookRow(
                                        book = book,
                                        dateFormatter = dateFormatter,
                                        onClick = { inspectedBookId = book.documentId }
                                    )
                                    if (idx < displayedBooks.lastIndex) {
                                        HorizontalDivider(
                                            color = ext.hairlineSubtle,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                }
                                if (sortedBooks.size > defaultLimit) {
                                    HorizontalDivider(color = ext.hairlineSubtle)
                                    TextButton(
                                        onClick = { showAllMostRead = !showAllMostRead },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (showAllMostRead) "Show fewer" else "View all ${sortedBooks.size} books",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Session log grouped by day
                groupedByDay.forEach { (dayLabel, daySessions) ->
                    item(key = "header_$dayLabel") {
                        Text(
                            text = dayLabel.uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkTertiary
                        )
                    }
                    item(key = "card_$dayLabel") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.hairlineSubtle)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                daySessions.forEachIndexed { idx, session ->
                                    val timeText = remember(session.startedAtMillis, timeFormatter) {
                                        timeFormatter.format(Date(session.startedAtMillis))
                                    }
                                    val deltaText = remember(session) { formatSessionDelta(session) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable { onOpenDocument(session.documentId) }
                                            .padding(horizontal = 16.dp, vertical = 13.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                            Text(
                                                text = session.documentTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = ext.inkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = listOfNotNull(
                                                    session.documentFormat.label,
                                                    timeText,
                                                    deltaText
                                                ).joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ext.inkTertiary
                                            )
                                        }
                                        Text(
                                            text = formatDurationQuietly(session.durationSeconds),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.inkSecondary
                                        )
                                    }
                                    if (idx < daySessions.lastIndex) {
                                        HorizontalDivider(
                                            color = ext.hairlineSubtle,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val activeDetail = inspectedDetail
    if (activeDetail != null) {
        BookStatsDetailSheet(
            detail = activeDetail,
            dateFormatter = dateFormatter,
            timeFormatter = timeFormatter,
            reducedMotion = reducedMotion,
            onOpenBook = { docId ->
                inspectedBookId = null
                onOpenDocument(docId)
            },
            onDismiss = { inspectedBookId = null }
        )
    }
}

@Composable
private fun StatCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    alignment: Alignment.Horizontal = Alignment.Start
) {
    val ext = SolipageTheme.colors
    Column(modifier = modifier, horizontalAlignment = alignment) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = SolipageSerif),
            color = ext.inkPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = ext.inkTertiary
        )
    }
}

@Composable
private fun ActivityChartCard(
    viewMode: ActivityViewMode,
    chartWindowLabel: String,
    buckets: List<ActivityBucket>,
    selectedBucket: ActivityBucket?,
    reducedMotion: Boolean,
    onSelectBucket: (ActivityBucket) -> Unit
) {
    val ext = SolipageTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    val maxSeconds = remember(buckets) {
        buckets.maxOfOrNull { it.totalSeconds }?.coerceAtLeast(1L) ?: 1L
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairlineSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (viewMode == ActivityViewMode.DAILY) "Daily activity" else "Weekly activity",
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.inkPrimary
                    )
                    if (chartWindowLabel.isNotBlank()) {
                        Text(
                            text = chartWindowLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (selectedBucket != null) {
                    Text(
                        text = "${selectedBucket.label} · ${formatDurationQuietly(selectedBucket.totalSeconds)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (selectedBucket != null) {
                val detailParts = buildList {
                    val countLabel = if (selectedBucket.sessionCount == 1) "1 session" else "${selectedBucket.sessionCount} sessions"
                    add(countLabel)
                    if (selectedBucket.pdfSeconds > 0L) add("PDF ${formatDurationQuietly(selectedBucket.pdfSeconds)}")
                    if (selectedBucket.epubSeconds > 0L) add("EPUB ${formatDurationQuietly(selectedBucket.epubSeconds)}")
                }
                Text(
                    text = detailParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkTertiary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val dense = buckets.size > 10
            val barSpacing = if (dense) 4.dp else 8.dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(122.dp),
                horizontalArrangement = Arrangement.spacedBy(barSpacing),
                verticalAlignment = Alignment.Bottom
            ) {
                buckets.forEachIndexed { idx, bucket ->
                    val isSelected = selectedBucket?.key == bucket.key
                    val targetFraction = if (bucket.totalSeconds > 0L) {
                        (bucket.totalSeconds.toFloat() / maxSeconds.toFloat()).coerceIn(0.08f, 1f)
                    } else {
                        0.03f
                    }
                    val heightFraction by animateFloatAsState(
                        targetValue = targetFraction,
                        animationSpec = if (reducedMotion) tween(0) else tween(220),
                        label = "activityBar_${bucket.key}"
                    )

                    val showLabel = !dense || idx == 0 || idx == buckets.lastIndex || idx % 4 == 0
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectBucket(bucket) }
                            .semantics {
                                contentDescription = "${bucket.label}, ${formatDurationQuietly(bucket.totalSeconds)}, ${bucket.sessionCount} sessions"
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(if (dense) 0.85f else 0.72f)
                                    .fillMaxHeight(heightFraction)
                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                    .background(
                                        when {
                                            bucket.totalSeconds <= 0L -> ext.hairlineSubtle
                                            isSelected -> primary
                                            else -> primary.copy(alpha = 0.42f)
                                        }
                                    )
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (showLabel) bucket.shortLabel else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) ext.inkPrimary else ext.inkTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FormatBreakdownCard(
    breakdown: List<FormatBreakdownEntry>,
    totalPagesRead: Int,
    totalProgressionDelta: Float
) {
    val ext = SolipageTheme.colors
    val pdfColor = Color(0xFF8B6F4E)
    val epubColor = Color(0xFF5D7A6E)
    val otherColor = ext.inkTertiary.copy(alpha = 0.55f)

    fun colorFor(format: DocumentFormat): Color = when (format) {
        DocumentFormat.PDF -> pdfColor
        DocumentFormat.EPUB -> epubColor
        else -> otherColor
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairlineSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Reading time breakdown",
                style = MaterialTheme.typography.titleSmall,
                color = ext.inkPrimary
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(ext.hairlineSubtle)
            ) {
                breakdown.forEach { entry ->
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(entry.fraction.coerceAtLeast(0.02f))
                            .background(colorFor(entry.format))
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                breakdown.forEach { entry ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(colorFor(entry.format))
                        )
                        Text(
                            text = "${entry.format.label} ${formatDurationQuietly(entry.totalSeconds)} (${ReadingStatisticsAggregator.formatPercent(entry.fraction)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkSecondary
                        )
                    }
                }
            }

            val measurableParts = buildList {
                if (totalPagesRead > 0) add("$totalPagesRead PDF ${if (totalPagesRead == 1) "page" else "pages"} viewed")
                if (totalProgressionDelta >= 0.01f) add("${(totalProgressionDelta * 100f).roundToInt()}% EPUB progress")
            }
            if (measurableParts.isNotEmpty()) {
                Text(
                    text = measurableParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkTertiary
                )
            }
        }
    }
}

@Composable
private fun MostReadBookRow(
    book: BookReadingStats,
    dateFormatter: SimpleDateFormat,
    onClick: () -> Unit
) {
    val ext = SolipageTheme.colors
    val progressLabel = when {
        book.format == DocumentFormat.PDF && book.totalPages != null && book.totalPages > 0 && book.lastPage != null ->
            "Page ${book.lastPage}/${book.totalPages}"
        book.progressFraction != null -> ReadingStatisticsAggregator.formatPercent(book.progressFraction)
        else -> null
    }
    val deltaLabel = when {
        book.format == DocumentFormat.PDF && book.totalPagesRead > 0 ->
            "${book.totalPagesRead} ${if (book.totalPagesRead == 1) "page" else "pages"}"
        book.format == DocumentFormat.EPUB && book.totalProgressionDelta != null && book.totalProgressionDelta >= 0.01f ->
            "+${(book.totalProgressionDelta * 100f).roundToInt()}%"
        else -> null
    }
    val lastOpenedText = remember(book.lastOpenedAtMillis, dateFormatter) {
        book.lastOpenedAtMillis?.let { dateFormatter.format(Date(it)) }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = book.title,
                style = MaterialTheme.typography.titleSmall,
                color = ext.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = listOfNotNull(
                    book.format.label,
                    if (book.sessionCount == 1) "1 session" else "${book.sessionCount} sessions",
                    progressLabel,
                    deltaLabel,
                    lastOpenedText?.let { "Last $it" }
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatDurationQuietly(book.totalSeconds),
                style = MaterialTheme.typography.labelLarge,
                color = ext.inkPrimary
            )
            if (book.sessionCount > 1) {
                Text(
                    text = "avg ${formatDurationQuietly(book.averageSessionSeconds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkTertiary
                )
            }
        }
    }
}

private fun formatSessionDelta(session: ReadingSessionItem): String? {
    return when (session.documentFormat) {
        DocumentFormat.PDF -> {
            val pages = session.pagesRead ?: return null
            if (pages <= 0) null else "$pages ${if (pages == 1) "page" else "pages"}"
        }
        DocumentFormat.EPUB -> {
            val delta = session.progressionDelta ?: return null
            if (!delta.isFinite() || delta < 0.01f) null else "+${(delta * 100f).roundToInt()}%"
        }
        else -> null
    }
}
