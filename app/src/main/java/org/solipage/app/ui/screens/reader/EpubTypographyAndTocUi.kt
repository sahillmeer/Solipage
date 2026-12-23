package org.solipage.app.ui.screens.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.solipage.app.data.epub.EpubFontOption
import org.solipage.app.data.epub.EpubTextAlignOption
import org.solipage.app.data.epub.EpubTocItem
import org.solipage.app.data.epub.EpubTypographyPreset
import org.solipage.app.data.epub.EpubTypographySettings
import org.solipage.app.ui.theme.SolipageSerif
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Calm, progressive-disclosure EPUB typography sheet with live preview.
 * Updates are applied live to Readium's `EpubNavigatorFragment` via `submitPreferences`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpubTypographySheet(
    settings: EpubTypographySettings,
    pageBackground: Color,
    pageInk: Color,
    pageMutedInk: Color,
    onSettingsChanged: (EpubTypographySettings) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activePreset = settings.matchingPreset()
    val previewFamily = when {
        settings.publisherStyles -> SolipageSerif
        settings.fontOption == EpubFontOption.SANS_SERIF -> FontFamily.SansSerif
        settings.fontOption == EpubFontOption.DUOSPACE -> FontFamily.Monospace
        else -> SolipageSerif
    }
    val previewAlign = when {
        settings.publisherStyles -> TextAlign.Start
        settings.textAlign == EpubTextAlignOption.JUSTIFY -> TextAlign.Justify
        else -> TextAlign.Start
    }
    val previewFontSp = (14.5 * settings.fontSizeScale).coerceIn(11.0, 24.0).sp
    val previewLineSp = (previewFontSp.value * if (settings.publisherStyles) 1.45 else settings.lineHeight).sp
    val previewMarginDp = (10 + (settings.pageMargins - 0.5) * 8).dp
    val previewParaSpaceDp = (if (settings.publisherStyles) 6.0 else 4.0 + settings.paragraphSpacing * 8.0).dp

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = pageBackground,
        contentColor = pageInk,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Typography",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = SolipageSerif),
                    color = pageInk
                )
                TextButton(
                    onClick = { onSettingsChanged(EpubTypographySettings()) }
                ) {
                    Text("Reset", color = pageMutedInk)
                }
            }

            // Live typography preview
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = pageInk.copy(alpha = 0.035f),
                border = BorderStroke(1.dp, pageInk.copy(alpha = 0.10f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = previewMarginDp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(previewParaSpaceDp)
                ) {
                    Text(
                        text = "The quiet room held the warmth of late afternoon light, each page turning without hurry.",
                        fontFamily = previewFamily,
                        fontSize = previewFontSp,
                        lineHeight = previewLineSp,
                        textAlign = previewAlign,
                        color = pageInk
                    )
                    Text(
                        text = "Spacing, margins, and type adjust live in the book behind this sheet.",
                        fontFamily = previewFamily,
                        fontSize = previewFontSp,
                        lineHeight = previewLineSp,
                        textAlign = previewAlign,
                        color = pageMutedInk
                    )
                }
            }

            // Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EpubTypographyPreset.entries.forEach { preset ->
                    val selected = activePreset == preset
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSettingsChanged(settings.applyPreset(preset)) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else pageInk.copy(alpha = 0.05f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            else pageInk.copy(alpha = 0.10f)
                        )
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.primary else pageInk,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Font size & Page margins (always available)
            TypographySliderRow(
                label = "Font size",
                valueLabel = "${(settings.fontSizeScale * 100.0).roundToInt()}%",
                value = settings.fontSizeScale.toFloat(),
                range = EpubTypographySettings.MIN_FONT_SIZE.toFloat()..EpubTypographySettings.MAX_FONT_SIZE.toFloat(),
                pageInk = pageInk,
                pageMutedInk = pageMutedInk,
                onValueChange = { onSettingsChanged(settings.copy(fontSizeScale = it.toDouble()).sanitized()) }
            )

            TypographySliderRow(
                label = "Page margins",
                valueLabel = "${String.format(Locale.ROOT, "%.1f", settings.pageMargins)}×",
                value = settings.pageMargins.toFloat(),
                range = EpubTypographySettings.MIN_PAGE_MARGINS.toFloat()..EpubTypographySettings.MAX_PAGE_MARGINS.toFloat(),
                pageInk = pageInk,
                pageMutedInk = pageMutedInk,
                onValueChange = { onSettingsChanged(settings.copy(pageMargins = it.toDouble()).sanitized()) }
            )

            HorizontalDivider(color = pageInk.copy(alpha = 0.10f))

            // Publisher styling toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Publisher styles",
                        style = MaterialTheme.typography.bodyMedium,
                        color = pageInk
                    )
                    Text(
                        text = if (settings.publisherStyles) "Using the book's original font and spacing"
                        else "Using Solipage font, spacing, and alignment",
                        style = MaterialTheme.typography.bodySmall,
                        color = pageMutedInk
                    )
                }
                Switch(
                    checked = settings.publisherStyles,
                    onCheckedChange = { enabled ->
                        val nextFont = if (!enabled && settings.fontOption == EpubFontOption.PUBLISHER) {
                            EpubFontOption.SERIF
                        } else {
                            settings.fontOption
                        }
                        onSettingsChanged(
                            settings.copy(publisherStyles = enabled, fontOption = nextFont).sanitized()
                        )
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            // Custom typography controls shown cleanly when publisher styles are off
            if (!settings.publisherStyles) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Font family",
                        style = MaterialTheme.typography.labelMedium,
                        color = pageMutedInk
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EpubFontOption.entries
                            .filter { it != EpubFontOption.PUBLISHER }
                            .forEach { option ->
                                val selected = settings.fontOption == option
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onSettingsChanged(settings.copy(fontOption = option).sanitized())
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else pageInk.copy(alpha = 0.05f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                        else pageInk.copy(alpha = 0.10f)
                                    )
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else pageInk,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                    }
                    Text(
                        text = settings.fontOption.licenseNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = pageMutedInk
                    )
                }

                TypographySliderRow(
                    label = "Line spacing",
                    valueLabel = "${String.format(Locale.ROOT, "%.1f", settings.lineHeight)}×",
                    value = settings.lineHeight.toFloat(),
                    range = EpubTypographySettings.MIN_LINE_HEIGHT.toFloat()..EpubTypographySettings.MAX_LINE_HEIGHT.toFloat(),
                    pageInk = pageInk,
                    pageMutedInk = pageMutedInk,
                    onValueChange = { onSettingsChanged(settings.copy(lineHeight = it.toDouble()).sanitized()) }
                )

                TypographySliderRow(
                    label = "Paragraph spacing",
                    valueLabel = "${String.format(Locale.ROOT, "%.1f", settings.paragraphSpacing)}×",
                    value = settings.paragraphSpacing.toFloat(),
                    range = EpubTypographySettings.MIN_PARAGRAPH_SPACING.toFloat()..EpubTypographySettings.MAX_PARAGRAPH_SPACING.toFloat(),
                    pageInk = pageInk,
                    pageMutedInk = pageMutedInk,
                    onValueChange = { onSettingsChanged(settings.copy(paragraphSpacing = it.toDouble()).sanitized()) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Alignment",
                        style = MaterialTheme.typography.labelMedium,
                        color = pageMutedInk
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EpubTextAlignOption.entries.forEach { align ->
                            val selected = settings.textAlign == align
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onSettingsChanged(settings.copy(textAlign = align).sanitized())
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                else pageInk.copy(alpha = 0.05f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                    else pageInk.copy(alpha = 0.10f)
                                )
                            ) {
                                Text(
                                    text = align.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary else pageInk,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TypographySliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    pageInk: Color,
    pageMutedInk: Color,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = pageMutedInk
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = pageInk
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = pageInk.copy(alpha = 0.14f)
            )
        )
    }
}

/**
 * Clean EPUB Table of Contents bottom sheet with current-chapter highlighting,
 * previous/next chapter buttons, and return-to-previous-position support.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpubTocSheet(
    bookTitle: String,
    items: List<EpubTocItem>,
    currentChapterIndex: Int?,
    canReturnToPreviousPosition: Boolean,
    pageBackground: Color,
    pageInk: Color,
    pageMutedInk: Color,
    onSelectChapter: (EpubTocItem) -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onReturnToPreviousPosition: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    LaunchedEffect(currentChapterIndex, items.size) {
        if (currentChapterIndex != null && currentChapterIndex in items.indices) {
            listState.scrollToItem((currentChapterIndex - 2).coerceAtLeast(0))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = pageBackground,
        contentColor = pageInk,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = "Contents",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = SolipageSerif),
                color = pageInk
            )
            Text(
                text = bookTitle,
                style = MaterialTheme.typography.bodySmall,
                color = pageMutedInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (canReturnToPreviousPosition) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onReturnToPreviousPosition() },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Return to previous position",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (items.isEmpty()) {
                Text(
                    text = "This EPUB does not include a table of contents.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = pageMutedInk,
                    modifier = Modifier.padding(vertical = 28.dp)
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                ) {
                    itemsIndexed(items, key = { _, item -> "${item.index}_${item.href}" }) { idx, item ->
                        val isCurrent = currentChapterIndex == idx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.09f)
                                    else Color.Transparent
                                )
                                .clickable { onSelectChapter(item) }
                                .padding(
                                    start = (12 + item.depth * 14).dp,
                                    end = 12.dp,
                                    top = 11.dp,
                                    bottom = 11.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isCurrent) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            } else {
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = item.title,
                                style = if (isCurrent) MaterialTheme.typography.titleSmall
                                else MaterialTheme.typography.bodyMedium,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else pageInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = pageInk.copy(alpha = 0.10f))
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val hasPrev = currentChapterIndex != null && currentChapterIndex > 0
                    val hasNext = currentChapterIndex == null || currentChapterIndex < items.lastIndex

                    TextButton(onClick = onPreviousChapter, enabled = hasPrev) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Previous chapter")
                    }
                    TextButton(onClick = onNextChapter, enabled = hasNext) {
                        Text("Next chapter")
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
