package org.solipage.app.ui.screens.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.solipage.app.domain.HighlightColor
import org.solipage.app.ui.theme.SolipageSerif

/**
 * Compact floating selection toolbar displayed while text is selected in an EPUB.
 * Offers the five Solipage literary highlight colours, annotation entry, and cancel.
 */
@Composable
fun EpubSelectionToolbar(
    pageBackground: Color,
    pageInk: Color,
    pageMutedInk: Color,
    isDarkTone: Boolean,
    onPickColor: (HighlightColor) -> Unit,
    onAddAnnotation: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 34.dp),
        shape = RoundedCornerShape(22.dp),
        color = pageBackground.copy(alpha = 0.97f),
        border = BorderStroke(1.dp, pageInk.copy(alpha = 0.14f)),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HighlightColor.entries.forEach { color ->
                    val swatch = Color(if (isDarkTone) color.darkHex else color.lightHex)
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(1.dp, pageInk.copy(alpha = 0.18f), CircleShape)
                            .clickable { onPickColor(color) }
                            .semantics {
                                contentDescription = "Highlight in ${color.label}"
                            }
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onAddAnnotation,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = "Add annotation",
                        tint = pageInk,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Cancel selection",
                        tint = pageMutedInk,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

/**
 * Shared bottom sheet for creating a new annotated EPUB highlight or editing/deleting
 * an existing highlight tapped inside the book.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpubHighlightEditorSheet(
    title: String,
    selectedText: String,
    initialColor: HighlightColor,
    initialAnnotation: String,
    isEditingExisting: Boolean,
    pageBackground: Color,
    pageInk: Color,
    pageMutedInk: Color,
    isDarkTone: Boolean,
    onSave: (color: HighlightColor, annotation: String) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var chosenColor by remember(selectedText, initialColor) { mutableStateOf(initialColor) }
    var annotationText by remember(selectedText, initialAnnotation) { mutableStateOf(initialAnnotation) }
    val activeAccent = Color(if (isDarkTone) chosenColor.darkHex else chosenColor.lightHex)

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
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = SolipageSerif),
                color = pageInk
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Selected excerpt preview with active highlight colour accent bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clip(RoundedCornerShape(10.dp))
                    .background(activeAccent.copy(alpha = if (isDarkTone) 0.16f else 0.22f))
                    .padding(end = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(activeAccent)
                )
                Text(
                    text = selectedText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SolipageSerif),
                    color = pageInk,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Colour",
                style = MaterialTheme.typography.labelLarge,
                color = pageMutedInk
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HighlightColor.entries.forEach { color ->
                    val swatch = Color(if (isDarkTone) color.darkHex else color.lightHex)
                    val selected = color == chosenColor
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) pageInk else pageInk.copy(alpha = 0.16f),
                                shape = CircleShape
                            )
                            .clickable { chosenColor = color }
                            .semantics {
                                contentDescription = "${color.label}${if (selected) ", selected" else ""}"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = Color(0xFF1F1B16),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            OutlinedTextField(
                value = annotationText,
                onValueChange = { annotationText = it },
                label = { Text("Annotation (optional)") },
                placeholder = { Text("Add a note about this passage…") },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = pageInk.copy(alpha = 0.55f),
                    unfocusedBorderColor = pageInk.copy(alpha = 0.18f),
                    focusedTextColor = pageInk,
                    unfocusedTextColor = pageInk,
                    focusedLabelColor = pageInk,
                    unfocusedLabelColor = pageMutedInk,
                    cursorColor = pageInk
                )
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEditingExisting && onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete highlight")
                    }
                } else {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = pageMutedInk)
                    }
                }

                Button(
                    onClick = { onSave(chosenColor, annotationText) },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(if (isEditingExisting) "Save changes" else "Save highlight")
                }
            }
        }
    }
}
