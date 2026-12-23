package org.solipage.app.ui.screens.collections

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.solipage.app.domain.CollectionItem
import org.solipage.app.domain.DocumentItem
import org.solipage.app.ui.components.LiteraryEmptyState
import org.solipage.app.ui.components.pressScale
import org.solipage.app.ui.components.rememberPressInteractionSource
import org.solipage.app.ui.theme.SolipageTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionsScreen(
    collections: List<CollectionItem>,
    documents: List<DocumentItem>,
    collectionDocumentMap: Map<Long, Set<Long>>,
    onCreateCollection: (name: String, description: String) -> Unit,
    onDeleteCollection: (Long) -> Unit,
    onToggleDocumentInCollection: (collectionId: Long, documentId: Long, isMember: Boolean) -> Unit,
    onOpenDocument: (Long) -> Unit
) {
    val ext = SolipageTheme.colors
    var showCreateDialog by remember { mutableStateOf(false) }
    var activeCollectionId by remember { mutableStateOf<Long?>(null) }

    val activeCollection = collections.find { it.id == activeCollectionId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Collections",
                    style = MaterialTheme.typography.displaySmall,
                    color = ext.inkPrimary
                )
                Text(
                    text = if (collections.isEmpty()) "Group volumes by subject or course"
                    else "${collections.size} ${if (collections.size == 1) "collection" else "collections"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkTertiary
                )
            }
            IconButton(onClick = { showCreateDialog = true }) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "New collection",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (collections.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = SolipageTheme.spacing.screenHorizontal)
                    .padding(bottom = 112.dp)
            ) {
                LiteraryEmptyState(
                    icon = Icons.Outlined.CollectionsBookmark,
                    title = "Create your first shelf",
                    description = "Organise essays, textbooks, research papers, or evening fiction into calm, user-defined collections.",
                    primaryActionLabel = "New collection",
                    onPrimaryAction = { showCreateDialog = true }
                )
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
                verticalArrangement = Arrangement.spacedBy(SolipageTheme.spacing.listGap)
            ) {
                items(collections, key = { it.id }) { collection ->
                    val interaction = rememberPressInteractionSource()
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressScale(interaction)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(interactionSource = interaction, indication = null) {
                                activeCollectionId = collection.id
                            },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.hairlineSubtle)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = collection.name,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = ext.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (collection.description.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = collection.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.inkSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteCollection(collection.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete collection",
                                        tint = ext.inkTertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = ext.hairlineSubtle)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (collection.previewTitles.isNotEmpty()) {
                                        collection.previewTitles.joinToString(" · ")
                                    } else {
                                        "Tap to assign documents"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.inkTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                                )
                                Text(
                                    text = "${collection.documentCount}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateCollectionDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, desc ->
                onCreateCollection(name, desc)
                showCreateDialog = false
            }
        )
    }

    if (activeCollection != null) {
        val memberIds = collectionDocumentMap[activeCollection.id].orEmpty()
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeCollectionId = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp)
                    .navigationBarsPadding()
            ) {
                Text(
                    text = activeCollection.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = ext.inkPrimary
                )
                if (activeCollection.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = activeCollection.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkSecondary
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "DOCUMENTS IN THIS SHELF",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkTertiary
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (documents.isEmpty()) {
                    Text(
                        text = "Import documents in your Library first, then assign them to \"${activeCollection.name}\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.inkSecondary,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    documents.forEach { doc ->
                        val isMember = doc.id in memberIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onToggleDocumentInCollection(activeCollection.id, doc.id, isMember)
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isMember) Icons.Outlined.CheckCircle
                                else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isMember) MaterialTheme.colorScheme.primary else ext.inkTertiary,
                                modifier = Modifier.size(21.dp)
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
                                    text = "${doc.format.label} · ${doc.readableSize}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.inkTertiary
                                )
                            }
                            if (isMember) {
                                TextButton(onClick = {
                                    activeCollectionId = null
                                    onOpenDocument(doc.id)
                                }) {
                                    Text("Open", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateCollectionDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String) -> Unit
) {
    val ext = SolipageTheme.colors
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "New collection",
                style = MaterialTheme.typography.headlineSmall,
                color = ext.inkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    placeholder = { Text("e.g. Modern History") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ext.hairline
                    )
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Note (optional)") },
                    placeholder = { Text("Course readings, essays, etc.") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ext.hairline
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, description) },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ext.inkSecondary)
            }
        }
    )
}
