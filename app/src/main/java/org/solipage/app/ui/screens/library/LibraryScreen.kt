package org.solipage.app.ui.screens.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.DocumentItem
import org.solipage.app.domain.LibraryFilter
import org.solipage.app.domain.LibrarySortOption
import org.solipage.app.domain.LibraryViewMode
import org.solipage.app.ui.components.BookCover
import org.solipage.app.ui.components.LiteraryEmptyState
import org.solipage.app.ui.components.pressScale
import org.solipage.app.ui.components.rememberPressInteractionSource
import org.solipage.app.ui.theme.SolipageTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryScreen(
    documents: List<DocumentItem>,
    query: String,
    formatFilter: DocumentFormat?,
    sortOption: LibrarySortOption,
    viewMode: LibraryViewMode,
    onQueryChange: (String) -> Unit,
    onFormatFilterChange: (DocumentFormat?) -> Unit,
    onSortChange: (LibrarySortOption) -> Unit,
    onViewModeChange: (LibraryViewMode) -> Unit,
    onImportDocuments: () -> Unit,
    onOpenDocument: (Long) -> Unit,
    onRemoveDocument: (Long) -> Unit
) {
    val ext = SolipageTheme.colors
    var sortMenuOpen by remember { mutableStateOf(false) }
    val dateFormatter = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }

    val filtered = remember(documents, query, formatFilter, sortOption) {
        LibraryFilter.filterAndSort(documents, query, formatFilter, sortOption)
    }

    val recentlyAdded = remember(documents) {
        documents.sortedByDescending { it.addedAtMillis }.take(3)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.displaySmall,
                    color = ext.inkPrimary
                )
                Text(
                    text = if (documents.isEmpty()) "Local documents only"
                    else "${documents.size} ${if (documents.size == 1) "document" else "documents"} · offline",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkTertiary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onImportDocuments) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Import document",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = {
                        onViewModeChange(
                            if (viewMode == LibraryViewMode.GRID) LibraryViewMode.LIST
                            else LibraryViewMode.GRID
                        )
                    }
                ) {
                    Icon(
                        imageVector = if (viewMode == LibraryViewMode.GRID) Icons.AutoMirrored.Outlined.ViewList
                        else Icons.Outlined.GridView,
                        contentDescription = if (viewMode == LibraryViewMode.GRID) "Switch to list view"
                        else "Switch to grid view",
                        tint = ext.inkSecondary
                    )
                }
                Box {
                    IconButton(onClick = { sortMenuOpen = true }) {
                        Icon(
                            imageVector = Icons.Outlined.SwapVert,
                            contentDescription = "Sort library",
                            tint = ext.inkSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuOpen,
                        onDismissRequest = { sortMenuOpen = false },
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        LibrarySortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (option == sortOption) "${option.label}  ·  Active" else option.label,
                                        color = if (option == sortOption) MaterialTheme.colorScheme.primary else ext.inkPrimary
                                    )
                                },
                                onClick = {
                                    onSortChange(option)
                                    sortMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Search input
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            placeholder = {
                Text(
                    text = "Search titles or formats…",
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
                unfocusedBorderColor = ext.hairlineSubtle,
                cursorColor = MaterialTheme.colorScheme.primary
            )
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Filter chips + active sort label
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterPill(
                label = "All",
                selected = formatFilter == null,
                onClick = { onFormatFilterChange(null) }
            )
            listOf(
                DocumentFormat.PDF,
                DocumentFormat.EPUB,
                DocumentFormat.TXT,
                DocumentFormat.MARKDOWN,
                DocumentFormat.CBZ
            ).forEach { format ->
                FilterPill(
                    label = format.label,
                    selected = formatFilter == format,
                    onClick = {
                        onFormatFilterChange(if (formatFilter == format) null else format)
                    }
                )
            }
            Text(
                text = "Sorted by ${sortOption.label}",
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkTertiary,
                modifier = Modifier.padding(start = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (documents.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 112.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                LiteraryEmptyState(
                    icon = Icons.Outlined.LocalLibrary,
                    title = "Your library is empty",
                    description = "Import documents directly from your device using Android's Storage Access Framework. Solipage never asks for broad storage access.",
                    primaryActionLabel = "Import documents",
                    onPrimaryAction = onImportDocuments
                )
            }
        } else if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 112.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                LiteraryEmptyState(
                    icon = Icons.Outlined.Search,
                    title = "No matching volumes",
                    description = "Try a different title, clear your search query, or switch the format filter.",
                    primaryActionLabel = "Clear filters",
                    onPrimaryAction = {
                        onQueryChange("")
                        onFormatFilterChange(null)
                    }
                )
            }
        } else if (viewMode == LibraryViewMode.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 110.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = SolipageTheme.spacing.screenHorizontal,
                    end = SolipageTheme.spacing.screenHorizontal,
                    top = 4.dp,
                    bottom = 112.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(SolipageTheme.spacing.gridColumnGap),
                verticalArrangement = Arrangement.spacedBy(SolipageTheme.spacing.gridRowGap)
            ) {
                if (query.isBlank() && formatFilter == null && recentlyAdded.isNotEmpty() && sortOption != LibrarySortOption.RECENTLY_ADDED) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        RecentlyAddedStrip(
                            items = recentlyAdded,
                            dateFormatter = dateFormatter,
                            onOpenDocument = onOpenDocument
                        )
                    }
                }
                items(filtered, key = { it.id }) { doc ->
                    GridDocumentCard(
                        document = doc,
                        onOpen = { onOpenDocument(doc.id) },
                        onRemove = { onRemoveDocument(doc.id) }
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = SolipageTheme.spacing.screenHorizontal,
                    end = SolipageTheme.spacing.screenHorizontal,
                    top = 4.dp,
                    bottom = 112.dp
                ),
                verticalArrangement = Arrangement.spacedBy(SolipageTheme.spacing.itemGap)
            ) {
                items(filtered, key = { it.id }) { doc ->
                    ListDocumentRow(
                        document = doc,
                        dateFormatter = dateFormatter,
                        onOpen = { onOpenDocument(doc.id) },
                        onRemove = { onRemoveDocument(doc.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentlyAddedStrip(
    items: List<DocumentItem>,
    dateFormatter: SimpleDateFormat,
    onOpenDocument: (Long) -> Unit
) {
    val ext = SolipageTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "RECENTLY ADDED",
            style = MaterialTheme.typography.labelSmall,
            color = ext.inkTertiary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.hairlineSubtle)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                items.forEachIndexed { idx, doc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDocument(doc.id) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BookCover(
                            title = doc.title,
                            format = doc.format,
                            hueIndex = doc.coverHueIndex,
                            compact = true,
                            cornerRadius = 5.dp,
                            modifier = Modifier.width(34.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = doc.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${doc.format.label} · ${remember(doc.addedAtMillis) { dateFormatter.format(Date(doc.addedAtMillis)) }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.inkTertiary
                            )
                        }
                    }
                    if (idx < items.lastIndex) {
                        androidx.compose.material3.HorizontalDivider(
                            color = ext.hairlineSubtle,
                            modifier = Modifier.padding(start = 60.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "ALL VOLUMES",
            style = MaterialTheme.typography.labelSmall,
            color = ext.inkTertiary
        )
    }
}

@Composable
private fun GridDocumentCard(
    document: DocumentItem,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    val ext = SolipageTheme.colors
    val interaction = rememberPressInteractionSource()
    var menuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction)
            .clip(RoundedCornerShape(10.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onOpen)
    ) {
        BookCover(
            title = document.title,
            format = document.format,
            hueIndex = document.coverHueIndex,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${document.format.label} · ${document.readableSize}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkTertiary,
                    maxLines = 1
                )
            }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Document options",
                        tint = ext.inkTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    DropdownMenuItem(
                        text = { Text("Remove from library", color = ext.bookmark) },
                        onClick = {
                            menuOpen = false
                            onRemove()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ListDocumentRow(
    document: DocumentItem,
    dateFormatter: SimpleDateFormat,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    val ext = SolipageTheme.colors
    val interaction = rememberPressInteractionSource()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction)
            .clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onOpen),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairlineSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BookCover(
                title = document.title,
                format = document.format,
                hueIndex = document.coverHueIndex,
                compact = true,
                cornerRadius = 6.dp,
                modifier = Modifier.width(50.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${document.format.label} · ${document.readableSize} · Added ${remember(document.addedAtMillis) { dateFormatter.format(Date(document.addedAtMillis)) }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Remove from library",
                    tint = ext.inkTertiary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val ext = SolipageTheme.colors
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            else ext.hairlineSubtle
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else ext.inkSecondary,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
        )
    }
}
