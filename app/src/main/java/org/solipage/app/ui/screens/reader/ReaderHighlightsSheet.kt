package org.solipage.app.ui.screens.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.solipage.app.domain.HighlightColor
import org.solipage.app.domain.HighlightDuplicateGuard
import org.solipage.app.domain.HighlightItem
import org.solipage.app.domain.HighlightLocationFormatter
import org.solipage.app.ui.theme.SolipageSerif

/**
 * Clean, distraction-free bottom sheet listing the active book's saved highlights
 * and annotations. Works identically for both PDF and EPUB documents.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InReaderHighlightsSheet(
    documentId: Long,
    bookTitle: String,
    highlights: List<HighlightItem>,
    pageBackground: Color,
    pageInk: Color,
    pageMutedInk: Color,
    isDarkTone: Boolean,
    onJumpToHighlight: (HighlightItem) -> Unit,
    onEditHighlight: (HighlightItem) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var colorFilter by remember(documentId) { mutableStateOf<HighlightColor?>(null) }
    val filtered = remember(highlights, documentId, colorFilter) {
        HighlightDuplicateGuard.sortForReader(
            highlights = highlights,
            documentId = documentId,
            colorFilter = colorFilter
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = pageBackground,
        contentColor = pageInk,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Highlights",
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = SolipageSerif),
                    color = pageInk
                )
                Text(
                    text = if (highlights.isEmpty()) bookTitle else "$bookTitle · ${highlights.size} saved",
                    style = MaterialTheme.typography.bodySmall,
                    color = pageMutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (highlights.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { colorFilter = null },
                        shape = RoundedCornerShape(10.dp),
                        color = if (colorFilter == null) pageInk.copy(alpha = 0.12f) else pageInk.copy(alpha = 0.05f),
                        border = BorderStroke(
                            1.dp,
                            if (colorFilter == null) pageInk.copy(alpha = 0.3f) else pageInk.copy(alpha = 0.1f)
                        )
                    ) {
                        Text(
                            text = "All",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (colorFilter == null) pageInk else pageMutedInk,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    HighlightColor.entries.forEach { color ->
                        val swatch = Color(if (isDarkTone) color.darkHex else color.lightHex)
                        val selected = colorFilter == color
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) pageInk else pageInk.copy(alpha = 0.18f),
                                    shape = CircleShape
                                )
                                .clickable { colorFilter = if (selected) null else color }
                                .semantics {
                                    contentDescription = "Filter ${color.label}${if (selected) ", active" else ""}"
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF1F1B16),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkBorder,
                        contentDescription = null,
                        tint = pageMutedInk.copy(alpha = 0.7f),
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = if (colorFilter != null) "No ${colorFilter!!.label.lowercase()} highlights"
                        else "No highlights in this book yet",
                        style = MaterialTheme.typography.titleSmall,
                        color = pageInk
                    )
                    Text(
                        text = if (colorFilter != null) "Select another colour or tap All."
                        else "Select a passage while reading to save highlights and annotations here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = pageMutedInk
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val accent = Color(if (isDarkTone) item.color.darkHex else item.color.lightHex)
                        val location = HighlightLocationFormatter.formatLocation(item)
                        val excerpt = HighlightLocationFormatter.displayExcerpt(item)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onJumpToHighlight(item) },
                            shape = RoundedCornerShape(14.dp),
                            color = pageInk.copy(alpha = if (isDarkTone) 0.06f else 0.035f),
                            border = BorderStroke(0.5.dp, pageInk.copy(alpha = 0.12f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .fillMaxHeight()
                                        .background(accent)
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = location,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = pageMutedInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { onEditHighlight(item) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = "Edit highlight",
                                                tint = pageMutedInk,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (item.selectedText.isNotBlank()) "\u201C$excerpt\u201D" else excerpt,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = SolipageSerif,
                                            fontStyle = if (item.selectedText.isNotBlank()) FontStyle.Italic else FontStyle.Normal
                                        ),
                                        color = pageInk,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.annotation.isNotBlank()) {
                                        Text(
                                            text = item.annotation,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = pageMutedInk,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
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
}
