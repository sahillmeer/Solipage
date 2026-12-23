package org.solipage.app.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.solipage.app.domain.DocumentItem
import org.solipage.app.ui.components.BookCover
import org.solipage.app.ui.components.LiteraryEmptyState
import org.solipage.app.ui.components.SolipageLogoMark
import org.solipage.app.ui.components.pressScale
import org.solipage.app.ui.components.rememberPressInteractionSource
import org.solipage.app.ui.theme.SolipageTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    documents: List<DocumentItem>,
    collectionsCount: Int,
    notesCount: Int,
    onImportDocuments: () -> Unit,
    onOpenDocument: (Long) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenCollections: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val ext = SolipageTheme.colors
    val greeting = remember { timeOfDayGreeting() }
    val dateLabel = remember {
        SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
    }

    val openedDocs = remember(documents) {
        documents.filter { it.lastOpenedAtMillis != null }
            .sortedByDescending { it.lastOpenedAtMillis }
    }
    val continueDoc = openedDocs.firstOrNull() ?: documents.firstOrNull()
    val recentShelf = remember(documents, continueDoc) {
        documents
            .filter { it.id != continueDoc?.id }
            .sortedWith(
                compareByDescending<DocumentItem> { it.lastOpenedAtMillis ?: 0L }
                    .thenByDescending { it.addedAtMillis }
            )
            .take(10)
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
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SolipageLogoMark(size = 24.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "SOLIPAGE",
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 2.sp
                        ),
                        color = ext.inkSecondary
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "Appearance and settings",
                        tint = ext.inkSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkTertiary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = greeting,
                style = MaterialTheme.typography.displaySmall,
                color = ext.inkPrimary
            )
        }

        // Continue Reading Hero
        item {
            SectionHeader(
                title = if (continueDoc?.lastOpenedAtMillis != null) "Continue reading" else "Ready on your desk",
                actionLabel = if (documents.isNotEmpty()) "Library" else null,
                onAction = if (documents.isNotEmpty()) onOpenLibrary else null
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (continueDoc != null) {
                ContinueReadingCard(
                    document = continueDoc,
                    onClick = { onOpenDocument(continueDoc.id) }
                )
            } else {
                LiteraryEmptyState(
                    icon = Icons.Outlined.AutoStories,
                    title = "An open desk awaits",
                    description = "Select a PDF, EPUB, or plain text file from your device using Android's private file picker. Nothing leaves your phone.",
                    primaryActionLabel = "Import a document",
                    onPrimaryAction = onImportDocuments,
                    secondaryActionLabel = "Browse Library",
                    onSecondaryAction = onOpenLibrary
                )
            }
        }

        // Recently opened / added horizontal shelf
        if (recentShelf.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recently opened",
                    actionLabel = "See all",
                    onAction = onOpenLibrary
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(recentShelf, key = { it.id }) { doc ->
                        val interaction = rememberPressInteractionSource()
                        Column(
                            modifier = Modifier
                                .width(112.dp)
                                .pressScale(interaction)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null
                                ) { onOpenDocument(doc.id) }
                        ) {
                            BookCover(
                                title = doc.title,
                                format = doc.format,
                                hueIndex = doc.coverHueIndex,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = doc.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${doc.format.label} · ${doc.readableSize}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.inkTertiary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Quick access row
        item {
            SectionHeader(title = "Quick access")
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickAccessTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.LocalLibrary,
                    title = "Library",
                    subtitle = if (documents.isEmpty()) "Empty" else "${documents.size} ${if (documents.size == 1) "volume" else "volumes"}",
                    onClick = onOpenLibrary
                )
                QuickAccessTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.CollectionsBookmark,
                    title = "Collections",
                    subtitle = if (collectionsCount == 0) "Organise" else "$collectionsCount shelves",
                    onClick = onOpenCollections
                )
                QuickAccessTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.EditNote,
                    title = "Notes",
                    subtitle = if (notesCount == 0) "Margin notes" else "$notesCount saved",
                    onClick = onOpenNotes
                )
            }
        }

        if (documents.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, ext.hairlineSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Add another file",
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.inkPrimary
                            )
                            Text(
                                text = "PDF, EPUB, TXT, MD, or CBZ via file picker",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.inkSecondary
                            )
                        }
                        Button(
                            onClick = onImportDocuments,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(
    document: DocumentItem,
    onClick: () -> Unit
) {
    val ext = SolipageTheme.colors
    val interaction = rememberPressInteractionSource()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction)
            .clip(RoundedCornerShape(22.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairlineSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BookCover(
                title = document.title,
                format = document.format,
                hueIndex = document.coverHueIndex,
                modifier = Modifier.width(86.dp)
            )
            Spacer(modifier = Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.format.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = document.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = ext.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = document.readableSize,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkSecondary
                )
                val progress = document.progressFraction
                if (progress != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = ext.hairlineSubtle
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Page ${document.lastPage} of ${document.totalPages}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkTertiary
                    )
                } else {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (document.lastOpenedAtMillis != null) "Resume reader" else "Open reader",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAccessTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = SolipageTheme.colors
    val interaction = rememberPressInteractionSource()
    Surface(
        modifier = modifier
            .pressScale(interaction)
            .clip(RoundedCornerShape(18.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairlineSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = ext.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val ext = SolipageTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = ext.inkPrimary
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private fun timeOfDayGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Quiet hours"
    }
}
