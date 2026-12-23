package org.solipage.app.ui.screens.activity

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.solipage.app.domain.ActivityBucket
import org.solipage.app.domain.BookDetailStats
import org.solipage.app.domain.BookDistributionSlice
import org.solipage.app.domain.BookReadingStats
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.ReadingStatisticsAggregator
import org.solipage.app.domain.formatDurationQuietly
import org.solipage.app.ui.theme.SolipageSerif
import org.solipage.app.ui.theme.SolipageTheme
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Restrained literary chart palette harmonized with the user's selected accent colour
 * and legible across Light, Dark, and AMOLED themes.
 */
@Composable
private fun rememberChartPalette(isDark: Boolean): List<Color> {
    val primary = MaterialTheme.colorScheme.primary
    return remember(primary, isDark) {
        if (isDark) {
            listOf(
                primary,
                Color(0xFFC8A97E),
                Color(0xFF7FA6C7),
                Color(0xFFB98884),
                Color(0xFF9F96C4),
                Color(0xFF8FB094),
                Color(0xFFB7A876),
                Color(0xFF8D949E)
            )
        } else {
            listOf(
                primary,
                Color(0xFF9A7B52),
                Color(0xFF4F7698),
                Color(0xFF9B6460),
                Color(0xFF6E6594),
                Color(0xFF567A5C),
                Color(0xFF8C7A45),
                Color(0xFF6E737B)
            )
        }
    }
}

/**
 * Interactive horizontal bar chart comparing reading time across individual books.
 * Supports expanding to inspect every book with recorded sessions (no arbitrary cap).
 */
@Composable
fun BookComparisonBarChartCard(
    books: List<BookReadingStats>,
    reducedMotion: Boolean,
    onInspectBook: (Long) -> Unit
) {
    val ext = SolipageTheme.colors
    val palette = rememberChartPalette(ext.isDark)
    val ranked = remember(books) { books.sortedByDescending { it.totalSeconds } }
    if (ranked.isEmpty()) return

    val maxSeconds = remember(ranked) {
        ranked.maxOfOrNull { it.totalSeconds }?.coerceAtLeast(1L) ?: 1L
    }
    var selectedBookId by remember(ranked) { mutableStateOf<Long?>(ranked.firstOrNull()?.documentId) }
    var showAll by remember(ranked.size) { mutableStateOf(false) }
    val defaultVisibleCount = 8
    val visibleBooks = if (showAll || ranked.size <= defaultVisibleCount) {
        ranked
    } else {
        ranked.take(defaultVisibleCount)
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Time by book",
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.inkPrimary
                    )
                    Text(
                        text = if (ranked.size == 1) "1 book compared" else "${ranked.size} books compared · tap to inspect",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkTertiary
                    )
                }
                val selected = ranked.find { it.documentId == selectedBookId }
                if (selected != null) {
                    TextButton(
                        onClick = { onInspectBook(selected.documentId) },
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text(
                            text = "Details",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            visibleBooks.forEachIndexed { idx, book ->
                val isSelected = selectedBookId == book.documentId
                val barColor = palette[idx % palette.size]
                val targetFraction = (book.totalSeconds.toFloat() / maxSeconds.toFloat()).coerceIn(0.03f, 1f)
                val animatedFraction by animateFloatAsState(
                    targetValue = targetFraction,
                    animationSpec = if (reducedMotion) tween(0) else tween(260),
                    label = "bookBar_${book.documentId}"
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) barColor.copy(alpha = 0.08f) else Color.Transparent)
                        .clickable {
                            if (isSelected) {
                                onInspectBook(book.documentId)
                            } else {
                                selectedBookId = book.documentId
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .semantics {
                            contentDescription = "${book.title}, ${formatDurationQuietly(book.totalSeconds)}, ${ReadingStatisticsAggregator.formatPercent(book.fractionOfTotal)}"
                        },
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = book.title,
                            style = if (isSelected) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
                            color = if (isSelected) ext.inkPrimary else ext.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 10.dp)
                        )
                        Text(
                            text = "${formatDurationQuietly(book.totalSeconds)} · ${ReadingStatisticsAggregator.formatPercent(book.fractionOfTotal)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) ext.inkPrimary else ext.inkTertiary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(ext.hairlineSubtle)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedFraction)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isSelected) barColor else barColor.copy(alpha = 0.62f))
                        )
                    }
                }
            }

            if (ranked.size > defaultVisibleCount) {
                TextButton(
                    onClick = { showAll = !showAll },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = if (showAll) "Show fewer" else "Show all ${ranked.size} books",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

/**
 * Interactive Compose Canvas donut chart displaying reading-time distribution across books.
 * Tapping either a donut segment or its legend entry highlights that book and shows its share.
 */
@Composable
fun BookDistributionDonutCard(
    slices: List<BookDistributionSlice>,
    totalSeconds: Long,
    reducedMotion: Boolean,
    onInspectBook: (Long) -> Unit
) {
    if (slices.isEmpty() || totalSeconds <= 0L) return
    val ext = SolipageTheme.colors
    val palette = rememberChartPalette(ext.isDark)
    var selectedKey by remember(slices) { mutableStateOf<String?>(null) }
    val selectedSlice = remember(slices, selectedKey) {
        slices.find { it.key == selectedKey }
    }

    val sweepProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = if (reducedMotion) tween(0) else tween(360),
        label = "donutSweep"
    )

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Reading distribution",
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.inkPrimary
                    )
                    Text(
                        text = "Tap a segment to inspect share",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkTertiary
                    )
                }
                val docId = selectedSlice?.documentId
                if (docId != null) {
                    TextButton(
                        onClick = { onInspectBook(docId) },
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text(
                            text = "Details",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(168.dp)
                        .pointerInput(slices) {
                            detectTapGestures { offset ->
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val dx = offset.x - cx
                                val dy = offset.y - cy
                                val radius = min(size.width, size.height) / 2f
                                val dist = hypot(dx, dy)
                                // Accept taps inside the ring band; tapping centre resets selection
                                if (dist < radius * 0.48f) {
                                    selectedKey = null
                                } else if (dist <= radius * 1.05f) {
                                    val angleFromEast = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
                                    val angleFromTopClockwise = (angleFromEast + 90f + 360f) % 360f
                                    val hit = ReadingStatisticsAggregator.findSliceAtAngle(slices, angleFromTopClockwise)
                                    selectedKey = if (hit?.key == selectedKey) null else hit?.key
                                }
                            }
                        }
                ) {
                    val strokePx = 24.dp.toPx()
                    val activeStrokePx = 29.dp.toPx()
                    val diameter = min(size.width, size.height) - activeStrokePx
                    val topLeft = Offset(
                        (size.width - diameter) / 2f,
                        (size.height - diameter) / 2f
                    )
                    val arcSize = Size(diameter, diameter)
                    val gapDeg = if (slices.size > 1) 1.8f else 0f

                    slices.forEachIndexed { idx, slice ->
                        val isSelected = selectedSlice?.key == slice.key
                        val hasSelection = selectedSlice != null
                        val baseColor = if (slice.isOtherGroup) {
                            ext.inkTertiary.copy(alpha = 0.55f)
                        } else {
                            palette[idx % palette.size]
                        }
                        val drawColor = if (hasSelection && !isSelected) {
                            baseColor.copy(alpha = 0.34f)
                        } else {
                            baseColor
                        }
                        val rawSweep = slice.sweepAngleDeg * sweepProgress
                        val sweep = (rawSweep - gapDeg).coerceAtLeast(if (rawSweep > 0f) 0.8f else 0f)
                        drawArc(
                            color = drawColor,
                            startAngle = slice.startAngleDeg + (gapDeg / 2f),
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(
                                width = if (isSelected) activeStrokePx else strokePx,
                                cap = StrokeCap.Butt
                            )
                        )
                    }
                }

                // Centre readout showing total or tapped segment contribution
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(100.dp)
                ) {
                    if (selectedSlice != null) {
                        Text(
                            text = ReadingStatisticsAggregator.formatPercent(selectedSlice.fraction),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = SolipageSerif),
                            color = ext.inkPrimary
                        )
                        Text(
                            text = formatDurationQuietly(selectedSlice.totalSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkSecondary
                        )
                    } else {
                        Text(
                            text = formatDurationQuietly(totalSeconds),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = SolipageSerif),
                            color = ext.inkPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (slices.size == 1) "1 book" else "${slices.sumOf { it.groupedBookCount }} books",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkTertiary
                        )
                    }
                }
            }

            // Tappable legend rows for clear phone readability & accessibility
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                slices.forEachIndexed { idx, slice ->
                    val isSelected = selectedSlice?.key == slice.key
                    val dotColor = if (slice.isOtherGroup) {
                        ext.inkTertiary.copy(alpha = 0.55f)
                    } else {
                        palette[idx % palette.size]
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) dotColor.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable {
                                if (isSelected && slice.documentId != null) {
                                    onInspectBook(slice.documentId)
                                } else {
                                    selectedKey = if (isSelected) null else slice.key
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).padding(end = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = slice.label,
                                style = if (isSelected) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
                                color = if (isSelected) ext.inkPrimary else ext.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${formatDurationQuietly(slice.totalSeconds)} (${ReadingStatisticsAggregator.formatPercent(slice.fraction)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) ext.inkPrimary else ext.inkTertiary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Dedicated modal bottom sheet displaying honest per-book statistics,
 * activity over time, and recorded sessions for the selected document.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookStatsDetailSheet(
    detail: BookDetailStats,
    dateFormatter: SimpleDateFormat,
    timeFormatter: SimpleDateFormat,
    reducedMotion: Boolean,
    onOpenBook: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = SolipageTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    val book = detail.book
    val progressLabel = when {
        book.format == DocumentFormat.PDF && book.totalPages != null && book.totalPages > 0 && book.lastPage != null ->
            "Page ${book.lastPage} of ${book.totalPages}"
        book.progressFraction != null ->
            "${ReadingStatisticsAggregator.formatPercent(book.progressFraction)} complete"
        else -> "Not yet recorded"
    }
    val lastOpenedText = remember(book.lastOpenedAtMillis, dateFormatter) {
        book.lastOpenedAtMillis?.let { dateFormatter.format(Date(it)) } ?: "—"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = ext.inkPrimary,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 26.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = book.format.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = primary
                )
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = SolipageSerif),
                    color = ext.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$progressLabel · Last opened $lastOpenedText",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkSecondary
                )
            }

            // 2x2 descriptive per-book stats
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, ext.hairlineSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        DetailMetricCell(
                            value = formatDurationQuietly(book.totalSeconds),
                            label = "Total reading time",
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricCell(
                            value = "${book.sessionCount}",
                            label = if (book.sessionCount == 1) "Session" else "Sessions",
                            alignment = Alignment.End,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider(color = ext.hairlineSubtle)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        DetailMetricCell(
                            value = formatDurationQuietly(book.averageSessionSeconds),
                            label = "Average session",
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricCell(
                            value = formatDurationQuietly(book.longestSessionSeconds),
                            label = "Longest session",
                            alignment = Alignment.End,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Progress delta if actually measured
            val deltaSummary = when {
                book.format == DocumentFormat.PDF && book.totalPagesRead > 0 ->
                    "${book.totalPagesRead} ${if (book.totalPagesRead == 1) "page" else "pages"} viewed in this period"
                book.format == DocumentFormat.EPUB && book.totalProgressionDelta != null && book.totalProgressionDelta >= 0.01f ->
                    "+${(book.totalProgressionDelta * 100f).roundToInt()}% progression recorded in this period"
                else -> null
            }
            if (deltaSummary != null) {
                Text(
                    text = deltaSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkSecondary
                )
            }

            // Book-scoped activity chart where data exists
            val activeBuckets = detail.buckets
            val maxSec = activeBuckets.maxOfOrNull { it.totalSeconds } ?: 0L
            if (maxSec > 0L && activeBuckets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ACTIVITY OVER TIME",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkTertiary
                        )
                        Text(
                            text = detail.chartWindowLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkTertiary
                        )
                    }
                    var selectedBookBucketKey by remember(activeBuckets) {
                        mutableStateOf(activeBuckets.lastOrNull { it.totalSeconds > 0L }?.key)
                    }
                    val selectedBookBucket = activeBuckets.find { it.key == selectedBookBucketKey }
                    if (selectedBookBucket != null) {
                        Text(
                            text = "${selectedBookBucket.label} · ${formatDurationQuietly(selectedBookBucket.totalSeconds)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkSecondary
                        )
                    }
                    val dense = activeBuckets.size > 10
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(82.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (dense) 3.dp else 6.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        activeBuckets.forEachIndexed { idx, bucket ->
                            val isSelected = selectedBookBucket?.key == bucket.key
                            val fraction = if (bucket.totalSeconds > 0L) {
                                (bucket.totalSeconds.toFloat() / maxSec.toFloat()).coerceIn(0.10f, 1f)
                            } else {
                                0.04f
                            }
                            val animFrac by animateFloatAsState(
                                targetValue = fraction,
                                animationSpec = if (reducedMotion) tween(0) else tween(200),
                                label = "bookDetailBar_${bucket.key}"
                            )
                            val showLbl = !dense || idx == 0 || idx == activeBuckets.lastIndex || idx % 4 == 0
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable { selectedBookBucketKey = bucket.key },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Box(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.75f)
                                            .fillMaxHeight(animFrac)
                                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                            .background(
                                                when {
                                                    bucket.totalSeconds <= 0L -> ext.hairlineSubtle
                                                    isSelected -> primary
                                                    else -> primary.copy(alpha = 0.45f)
                                                }
                                            )
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (showLbl) bucket.shortLabel else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) ext.inkPrimary else ext.inkTertiary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Recent sessions for this book
            if (detail.sessions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (detail.sessions.size > 10) "RECENT SESSIONS (10 OF ${detail.sessions.size})" else "RECORDED SESSIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkTertiary
                    )
                    detail.sessions.take(10).forEach { session ->
                        val dateStr = dateFormatter.format(Date(session.startedAtMillis))
                        val timeStr = timeFormatter.format(Date(session.startedAtMillis))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$dateStr · $timeStr",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.inkSecondary
                            )
                            Text(
                                text = formatDurationQuietly(session.durationSeconds),
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.inkPrimary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Close", color = ext.inkSecondary)
                }
                Button(
                    onClick = { onOpenBook(book.documentId) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.4f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Open book")
                }
            }
        }
    }
}

@Composable
private fun DetailMetricCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    alignment: Alignment.Horizontal = Alignment.Start
) {
    val ext = SolipageTheme.colors
    Column(modifier = modifier, horizontalAlignment = alignment) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = SolipageSerif),
            color = ext.inkPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ext.inkTertiary
        )
    }
}
