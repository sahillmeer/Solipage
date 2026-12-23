package org.solipage.app.ui.screens.notes

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.DocumentItem
import org.solipage.app.domain.HighlightColor
import org.solipage.app.domain.HighlightItem
import org.solipage.app.domain.HighlightLocationFormatter
import org.solipage.app.domain.MarginEntry
import org.solipage.app.domain.NoteItem
import org.solipage.app.domain.NoteKind
import org.solipage.app.domain.NotesContentTab
import org.solipage.app.domain.NotesSortOption
import org.solipage.app.domain.UnifiedMarginEntriesBuilder
import org.solipage.app.ui.components.LiteraryEmptyState
import org.solipage.app.ui.screens.library.FilterPill
import org.solipage.app.ui.screens.reader.EpubHighlightEditorSheet
import org.solipage.app.ui.screens.reader.PdfHighlightEditorSheet
import org.solipage.app.ui.theme.SolipageSerif
import org.solipage.app.ui.theme.SolipageTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotesScreen(
    notes: List<NoteItem>,
    highlights: List<HighlightItem>,
    documents: List<DocumentItem>,
    query: String,
    activeTab: NotesContentTab,
    documentFilterId: Long?,
    colorFilter: HighlightColor?,
    formatFilter: DocumentFormat?,
    onQueryChange: (String) -> Unit,
    onTabChange: (NotesContentTab) -> Unit,
    onDocumentFilterChange: (Long?) -> Unit,
    onColorFilterChange: (HighlightColor?) -> Unit,
    onFormatFilterChange: (DocumentFormat?) -> Unit,
    onClearFilters: () -> Unit,
    onAddNote: (documentId: Long?, kind: NoteKind, excerpt: String, body: String, pageLabel: String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onUpdateHighlight: (highlightId: Long, color: HighlightColor, annotation: String) -> Unit,
    onDeleteHighlight: (Long) -> Unit,
    onOpenHighlight: (HighlightItem) -> Unit,
    onOpenDocument: (Long) -> Unit
) {
    val ext = SolipageTheme.colors
    val context = LocalContext.current
    val isDarkTheme = ext.isDark
    var showComposeSheet by remember { mutableStateOf(false) }
    var showDocumentPicker by remember { mutableStateOf(false) }
    var editingHighlight by remember { mutableStateOf<HighlightItem?>(null) }
    var sortOption by remember { mutableStateOf(NotesSortOption.RECENT) }
    var pendingDeleteHighlight by remember { mutableStateOf<HighlightItem?>(null) }
    var pendingDeleteNote by remember { mutableStateOf<NoteItem?>(null) }
    val dateFormatter = remember { SimpleDateFormat("d MMM · HH:mm", Locale.getDefault()) }

    val hasAnyFilter = query.isNotBlank() ||
        documentFilterId != null ||
        colorFilter != null ||
        formatFilter != null

    val entries = remember(activeTab, highlights, notes, query, documentFilterId, colorFilter, formatFilter, sortOption) {
        UnifiedMarginEntriesBuilder.build(
            tab = activeTab,
            highlights = highlights,
            notes = notes,
            query = query,
            documentFilterId = documentFilterId,
            colorFilter = colorFilter,
            formatFilter = formatFilter,
            sortOption = sortOption
        )
    }

    // Documents that actually have highlights (plus any currently selected filter doc)
    val filterableDocuments = remember(documents, highlights, documentFilterId) {
        val docIds = highlights.mapTo(HashSet()) { it.documentId }
        if (documentFilterId != null) docIds.add(documentFilterId)
        documents.filter { it.id in docIds }
    }
    val selectedDocTitle = remember(filterableDocuments, documentFilterId) {
        filterableDocuments.find { it.id == documentFilterId }?.title
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Notes",
                    style = MaterialTheme.typography.displaySmall,
                    color = ext.inkPrimary
                )
                Text(
                    text = "Highlights, marginalia, and linked thoughts",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkTertiary
                )
            }
            IconButton(onClick = { showComposeSheet = true }) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "New note",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            placeholder = {
                Text(
                    text = "Search highlights, notes & books…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.inkTertiary
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = ext.inkTertiary,
                    modifier = Modifier.size(19.dp)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear search",
                            tint = ext.inkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                unfocusedBorderColor = ext.hairlineSubtle
            )
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Three content tabs: All, Highlights, Notes
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NotesContentTab.entries.forEach { tab ->
                FilterPill(
                    label = tab.label,
                    selected = activeTab == tab,
                    onClick = { onTabChange(tab) }
                )
            }
        }

        // Compact sort chips when entries exist
        if (highlights.size + notes.size > 1) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NotesSortOption.entries.forEach { option ->
                    if (option != NotesSortOption.COLOR || activeTab != NotesContentTab.NOTES) {
                        FilterPill(
                            label = option.label,
                            selected = sortOption == option,
                            onClick = { sortOption = option }
                        )
                    }
                }
            }
        }

        // Compact highlight filter controls (format, document, colour, clear)
        if (activeTab != NotesContentTab.NOTES && (highlights.isNotEmpty() || documentFilterId != null || colorFilter != null || formatFilter != null)) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterPill(
                    label = "PDF",
                    selected = formatFilter == DocumentFormat.PDF,
                    onClick = {
                        onFormatFilterChange(if (formatFilter == DocumentFormat.PDF) null else DocumentFormat.PDF)
                    }
                )
                FilterPill(
                    label = "EPUB",
                    selected = formatFilter == DocumentFormat.EPUB,
                    onClick = {
                        onFormatFilterChange(if (formatFilter == DocumentFormat.EPUB) null else DocumentFormat.EPUB)
                    }
                )

                if (filterableDocuments.isNotEmpty()) {
                    FilterPill(
                        label = selectedDocTitle?.let { if (it.length > 16) "${it.take(15)}…" else it } ?: "Document",
                        selected = documentFilterId != null,
                        onClick = { showDocumentPicker = true }
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                HighlightColor.entries.forEach { color ->
                    val swatch = Color(if (isDarkTheme) color.darkHex else color.lightHex)
                    val selected = colorFilter == color
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) ext.inkPrimary else ext.hairline,
                                shape = CircleShape
                            )
                            .clickable {
                                onColorFilterChange(if (selected) null else color)
                            }
                            .semantics {
                                contentDescription = "Filter by ${color.label}${if (selected) ", active" else ""}"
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

                if (hasAnyFilter) {
                    TextButton(
                        onClick = onClearFilters,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {
            entries.isEmpty() && hasAnyFilter -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 112.dp)
                ) {
                    LiteraryEmptyState(
                        icon = Icons.Outlined.FilterList,
                        title = "No matching entries",
                        description = "Try clearing your search or resetting the active document, format, and colour filters.",
                        primaryActionLabel = "Clear filters",
                        onPrimaryAction = onClearFilters
                    )
                }
            }

            documents.isEmpty() && notes.isEmpty() && highlights.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 112.dp)
                ) {
                    LiteraryEmptyState(
                        icon = Icons.Outlined.LibraryBooks,
                        title = "No documents yet",
                        description = "Import a PDF or EPUB to highlight passages inside your books, or write a standalone note right here.",
                        primaryActionLabel = "Write a note",
                        onPrimaryAction = { showComposeSheet = true }
                    )
                }
            }

            activeTab == NotesContentTab.HIGHLIGHTS && highlights.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 112.dp)
                ) {
                    LiteraryEmptyState(
                        icon = Icons.Outlined.BookmarkBorder,
                        title = "No highlights yet",
                        description = if (documents.isEmpty()) {
                            "Import a PDF or EPUB to start highlighting passages."
                        } else {
                            "Select text in an EPUB or enter highlight mode in a PDF to collect passages here."
                        },
                        primaryActionLabel = "Show all entries",
                        onPrimaryAction = { onTabChange(NotesContentTab.ALL) }
                    )
                }
            }

            notes.isEmpty() && highlights.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 112.dp)
                ) {
                    LiteraryEmptyState(
                        icon = Icons.Outlined.EditNote,
                        title = "Quiet margins",
                        description = "Highlight passages inside your PDF and EPUB books, or capture standalone notes linked to your library.",
                        primaryActionLabel = "Write a note",
                        onPrimaryAction = { showComposeSheet = true }
                    )
                }
            }

            activeTab == NotesContentTab.NOTES && notes.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 112.dp)
                ) {
                    LiteraryEmptyState(
                        icon = Icons.Outlined.EditNote,
                        title = "No standalone notes",
                        description = "Record reflections, citations, or reminders linked to any book in your library.",
                        primaryActionLabel = "Write a note",
                        onPrimaryAction = { showComposeSheet = true }
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = SolipageTheme.spacing.screenHorizontal,
                        end = SolipageTheme.spacing.screenHorizontal,
                        top = 4.dp,
                        bottom = 112.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(SolipageTheme.spacing.listGap)
                ) {
                    items(entries, key = { it.stableKey }) { entry ->
                        when (entry) {
                            is MarginEntry.HighlightEntry -> HighlightCard(
                                highlight = entry.highlight,
                                isDarkTheme = isDarkTheme,
                                dateFormatter = dateFormatter,
                                onOpen = { onOpenHighlight(entry.highlight) },
                                onEdit = { editingHighlight = entry.highlight },
                                onCopy = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val text = HighlightLocationFormatter.formatShareableText(entry.highlight)
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Solipage highlight", text))
                                    Toast.makeText(context, "Highlight copied", Toast.LENGTH_SHORT).show()
                                },
                                onDelete = { pendingDeleteHighlight = entry.highlight }
                            )

                            is MarginEntry.NoteEntry -> NoteCard(
                                note = entry.note,
                                dateFormatter = dateFormatter,
                                onOpenDocument = onOpenDocument,
                                onDelete = { pendingDeleteNote = entry.note }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showComposeSheet) {
        ComposeNoteSheet(
            documents = documents,
            onDismiss = { showComposeSheet = false },
            onSave = { docId, kind, excerpt, body, pageLabel ->
                onAddNote(docId, kind, excerpt, body, pageLabel)
                showComposeSheet = false
            }
        )
    }

    if (showDocumentPicker) {
        DocumentFilterSheet(
            documents = filterableDocuments,
            selectedDocumentId = documentFilterId,
            onSelect = { docId ->
                onDocumentFilterChange(docId)
                showDocumentPicker = false
            },
            onDismiss = { showDocumentPicker = false }
        )
    }

    val hlToEdit = editingHighlight
    if (hlToEdit != null) {
        val pageBg = MaterialTheme.colorScheme.surface
        val pageInk = ext.inkPrimary
        val pageMuted = ext.inkTertiary
        if (hlToEdit.format == DocumentFormat.PDF) {
            PdfHighlightEditorSheet(
                title = "Edit highlight",
                excerptLabel = HighlightLocationFormatter.displayExcerpt(hlToEdit),
                pageNumberOneBased = hlToEdit.pageNumberOneBased ?: 1,
                initialColor = hlToEdit.color,
                initialAnnotation = hlToEdit.annotation,
                isEditingExisting = true,
                pageBackground = pageBg,
                pageInk = pageInk,
                pageMutedInk = pageMuted,
                isDarkTone = isDarkTheme,
                onSave = { color, annotation ->
                    onUpdateHighlight(hlToEdit.id, color, annotation)
                    editingHighlight = null
                },
                onDelete = {
                    pendingDeleteHighlight = hlToEdit
                    editingHighlight = null
                },
                onDismiss = { editingHighlight = null }
            )
        } else {
            EpubHighlightEditorSheet(
                title = "Edit highlight",
                selectedText = HighlightLocationFormatter.displayExcerpt(hlToEdit),
                initialColor = hlToEdit.color,
                initialAnnotation = hlToEdit.annotation,
                isEditingExisting = true,
                pageBackground = pageBg,
                pageInk = pageInk,
                pageMutedInk = pageMuted,
                isDarkTone = isDarkTheme,
                onSave = { color, annotation ->
                    onUpdateHighlight(hlToEdit.id, color, annotation)
                    editingHighlight = null
                },
                onDelete = {
                    pendingDeleteHighlight = hlToEdit
                    editingHighlight = null
                },
                onDismiss = { editingHighlight = null }
            )
        }
    }

    val confirmHl = pendingDeleteHighlight
    if (confirmHl != null) {
        ConfirmDeleteEntryDialog(
            title = "Delete highlight?",
            message = "This removes the highlight and any attached annotation from the book.",
            onConfirm = {
                onDeleteHighlight(confirmHl.id)
                pendingDeleteHighlight = null
            },
            onDismiss = { pendingDeleteHighlight = null }
        )
    }

    val confirmNote = pendingDeleteNote
    if (confirmNote != null) {
        ConfirmDeleteEntryDialog(
            title = "Delete note?",
            message = "This permanently removes this note from Solipage.",
            onConfirm = {
                onDeleteNote(confirmNote.id)
                pendingDeleteNote = null
            },
            onDismiss = { pendingDeleteNote = null }
        )
    }
}

@Composable
private fun ConfirmDeleteEntryDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = SolipageTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = SolipageSerif),
                color = ext.inkPrimary
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.inkSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ext.inkSecondary)
            }
        }
    )
}

@Composable
private fun HighlightCard(
    highlight: HighlightItem,
    isDarkTheme: Boolean,
    dateFormatter: SimpleDateFormat,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = SolipageTheme.colors
    val accent = Color(if (isDarkTheme) highlight.color.darkHex else highlight.color.lightHex)
    val locationLabel = remember(highlight.format, highlight.pageIndex, highlight.locatorJson) {
        HighlightLocationFormatter.formatLocation(highlight)
    }
    val excerptText = remember(highlight.selectedText) {
        HighlightLocationFormatter.displayExcerpt(highlight)
    }
    val dateText = remember(highlight.updatedAtMillis, dateFormatter) {
        dateFormatter.format(Date(highlight.updatedAtMillis))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairlineSubtle)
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
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = highlight.format.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkSecondary
                        )
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkTertiary
                        )
                        Text(
                            text = locationLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onCopy, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy highlight",
                                tint = ext.inkTertiary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit highlight",
                                tint = ext.inkTertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete highlight",
                                tint = ext.inkTertiary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (highlight.selectedText.isNotBlank()) "“$excerptText”" else excerptText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = SolipageSerif,
                        fontStyle = if (highlight.selectedText.isNotBlank()) FontStyle.Italic else FontStyle.Normal
                    ),
                    color = ext.inkPrimary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )

                if (highlight.annotation.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = highlight.annotation,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = highlight.documentTitle?.takeIf { it.isNotBlank() } ?: "Unknown document",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    )
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkTertiary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocumentFilterSheet(
    documents: List<DocumentItem>,
    selectedDocumentId: Long?,
    onSelect: (Long?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = SolipageTheme.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Filter by document",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = SolipageSerif),
                color = ext.inkPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))

            DocumentPickerRow(
                title = "All documents",
                subtitle = null,
                selected = selectedDocumentId == null,
                onClick = { onSelect(null) }
            )
            Spacer(modifier = Modifier.height(4.dp))
            documents.forEach { doc ->
                DocumentPickerRow(
                    title = doc.title,
                    subtitle = doc.format.label,
                    selected = selectedDocumentId == doc.id,
                    onClick = { onSelect(doc.id) }
                )
            }
        }
    }
}

@Composable
private fun DocumentPickerRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val ext = SolipageTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else ext.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkTertiary
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun NoteCard(
    note: NoteItem,
    dateFormatter: SimpleDateFormat,
    onOpenDocument: (Long) -> Unit,
    onDelete: () -> Unit
) {
    val ext = SolipageTheme.colors
    val dateText = remember(note.updatedAtMillis, dateFormatter) {
        dateFormatter.format(Date(note.updatedAtMillis))
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairlineSubtle)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = note.kind.label.uppercase(Locale.ROOT),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (note.kind == NoteKind.HIGHLIGHT) ext.bookmark else MaterialTheme.colorScheme.primary
                    )
                    if (note.pageLabel.isNotBlank()) {
                        Text(
                            text = "  ·  ${note.pageLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkTertiary
                        )
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete note",
                        tint = ext.inkTertiary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            if (note.excerpt.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(36.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(ext.bookmark.copy(alpha = 0.7f))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "“${note.excerpt}”",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = SolipageSerif,
                            fontStyle = FontStyle.Italic
                        ),
                        color = ext.inkSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = note.body,
                style = MaterialTheme.typography.bodyLarge,
                color = ext.inkPrimary
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (note.documentId != null && !note.documentTitle.isNullOrBlank()) {
                    Text(
                        text = note.documentTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onOpenDocument(note.documentId) }
                    )
                } else {
                    Text(
                        text = "Standalone note",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkTertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkTertiary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposeNoteSheet(
    documents: List<DocumentItem>,
    onDismiss: () -> Unit,
    onSave: (documentId: Long?, kind: NoteKind, excerpt: String, body: String, pageLabel: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = SolipageTheme.colors

    var kind by remember { mutableStateOf(NoteKind.NOTE) }
    var selectedDocId by remember { mutableStateOf<Long?>(null) }
    var excerpt by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var pageLabel by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "New margin entry",
                style = MaterialTheme.typography.headlineMedium,
                color = ext.inkPrimary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterPill(label = "Note", selected = kind == NoteKind.NOTE, onClick = { kind = NoteKind.NOTE })
                FilterPill(
                    label = "Highlight",
                    selected = kind == NoteKind.HIGHLIGHT,
                    onClick = { kind = NoteKind.HIGHLIGHT }
                )
            }

            if (documents.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "LINKED DOCUMENT (OPTIONAL)",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkTertiary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterPill(
                            label = "None",
                            selected = selectedDocId == null,
                            onClick = { selectedDocId = null }
                        )
                        documents.take(8).forEach { doc ->
                            FilterPill(
                                label = doc.title.take(18),
                                selected = selectedDocId == doc.id,
                                onClick = { selectedDocId = doc.id }
                            )
                        }
                    }
                }
            }

            if (kind == NoteKind.HIGHLIGHT) {
                OutlinedTextField(
                    value = excerpt,
                    onValueChange = { excerpt = it },
                    label = { Text("Quoted passage") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ext.hairline
                    )
                )
            }

            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text(if (kind == NoteKind.HIGHLIGHT) "Annotation" else "Note") },
                placeholder = { Text("Your reflection or reference…") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = ext.hairline
                )
            )

            OutlinedTextField(
                value = pageLabel,
                onValueChange = { pageLabel = it },
                label = { Text("Page or section (optional)") },
                placeholder = { Text("e.g. p. 42") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = ext.hairline
                )
            )

            Button(
                onClick = { onSave(selectedDocId, kind, excerpt, body, pageLabel) },
                enabled = body.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 13.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Save entry", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
