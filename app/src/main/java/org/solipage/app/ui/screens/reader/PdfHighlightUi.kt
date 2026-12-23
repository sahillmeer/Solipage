package org.solipage.app.ui.screens.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.solipage.app.data.pdf.PdfAppearanceTheme
import org.solipage.app.data.pdf.PdfHighlightCapability
import org.solipage.app.data.pdf.PdfHighlightDraft
import org.solipage.app.data.pdf.PdfHighlightMath
import org.solipage.app.data.pdf.PdfHighlightMode
import org.solipage.app.domain.HighlightColor
import org.solipage.app.domain.HighlightItem
import org.solipage.app.domain.PdfNormalizedRect
import org.solipage.app.ui.theme.SolipageSerif

/**
 * Lightweight Compose [Canvas] overlay rendered strictly inside a PDF page surface so
 * normalized `[0..1]` highlight rects stay aligned across zoom, pan, scrolling, and rotation.
 */
@Composable
fun PdfHighlightOverlayCanvas(
    pageHighlights: List<HighlightItem>,
    appearanceTheme: PdfAppearanceTheme,
    draftRects: List<PdfNormalizedRect>,
    draftColor: HighlightColor,
    liveDragRect: PdfNormalizedRect?,
    targetHighlightId: Long?,
    targetPulseAlpha: Float,
    modifier: Modifier = Modifier
) {
    if (pageHighlights.isEmpty() && draftRects.isEmpty() && liveDragRect == null) return

    val fillAlpha = PdfHighlightMath.overlayFillAlpha(appearanceTheme)
    val cornerPx = 4f

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Saved highlights
        for (item in pageHighlights) {
            val baseColor = Color(PdfHighlightMath.baseTintHex(item.color, appearanceTheme))
            val fillColor = baseColor.copy(alpha = fillAlpha)
            val isTarget = targetHighlightId != null && item.id == targetHighlightId && targetPulseAlpha > 0f
            val borderColor = if (isTarget) {
                baseColor.copy(alpha = (0.55f + 0.45f * targetPulseAlpha).coerceIn(0f, 1f))
            } else {
                null
            }

            for (rect in item.rects) {
                val px = PdfHighlightMath.normalizedToCanvasRect(rect, w, h)
                val topLeft = Offset(px.left, px.top)
                val rectSize = Size(px.right - px.left, px.bottom - px.top)
                val radius = CornerRadius(cornerPx, cornerPx)
                drawRoundRect(
                    color = fillColor,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = radius
                )
                if (borderColor != null) {
                    drawRoundRect(
                        color = borderColor,
                        topLeft = topLeft,
                        size = rectSize,
                        cornerRadius = radius,
                        style = Stroke(width = 3f)
                    )
                }
            }
        }

        // Pending draft selection preview
        if (draftRects.isNotEmpty()) {
            val base = Color(PdfHighlightMath.baseTintHex(draftColor, appearanceTheme))
            val previewFill = base.copy(alpha = (fillAlpha + 0.10f).coerceAtMost(0.52f))
            val previewBorder = base.copy(alpha = 0.85f)
            for (rect in draftRects) {
                val px = PdfHighlightMath.normalizedToCanvasRect(rect, w, h)
                val topLeft = Offset(px.left, px.top)
                val rectSize = Size(px.right - px.left, px.bottom - px.top)
                val radius = CornerRadius(cornerPx, cornerPx)
                drawRoundRect(
                    color = previewFill,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = radius
                )
                drawRoundRect(
                    color = previewBorder,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = radius,
                    style = Stroke(width = 2f)
                )
            }
        }

        // Active live finger-drag box
        if (liveDragRect != null && liveDragRect.isValid()) {
            val base = Color(PdfHighlightMath.baseTintHex(draftColor, appearanceTheme))
            val px = PdfHighlightMath.normalizedToCanvasRect(liveDragRect, w, h)
            val topLeft = Offset(px.left, px.top)
            val rectSize = Size(px.right - px.left, px.bottom - px.top)
            val radius = CornerRadius(cornerPx, cornerPx)
            drawRoundRect(
                color = base.copy(alpha = (fillAlpha + 0.08f).coerceAtMost(0.48f)),
                topLeft = topLeft,
                size = rectSize,
                cornerRadius = radius
            )
            drawRoundRect(
                color = base.copy(alpha = 0.90f),
                topLeft = topLeft,
                size = rectSize,
                cornerRadius = radius,
                style = Stroke(width = 2.5f)
            )
        }
    }
}

/**
 * Compact floating toolbar shown while the user is creating highlights on a PDF page.
 */
@Composable
fun PdfHighlightToolbar(
    capability: PdfHighlightCapability,
    mode: PdfHighlightMode,
    activeColor: HighlightColor,
    draft: PdfHighlightDraft?,
    pageBackground: Color,
    pageInk: Color,
    pageMutedInk: Color,
    isDarkTone: Boolean,
    onSelectMode: (PdfHighlightMode) -> Unit,
    onSelectColor: (HighlightColor) -> Unit,
    onSaveDraft: () -> Unit,
    onAnnotateDraft: () -> Unit,
    onClearDraft: () -> Unit,
    onExit: () -> Unit,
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top row: mode selector + status/hint + exit
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (capability.supportsNativeTextSelection) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(pageInk.copy(alpha = 0.06f))
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        PdfHighlightMode.entries.forEach { option ->
                            val selected = option == mode
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) pageInk.copy(alpha = 0.12f) else Color.Transparent)
                                    .clickable { onSelectMode(option) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) pageInk else pageMutedInk
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Region highlight",
                        style = MaterialTheme.typography.labelMedium,
                        color = pageInk
                    )
                }

                val hintText = when {
                    draft != null && draft.usedRegionFallback -> "No text layer · region"
                    draft != null && draft.selectedText.isNotBlank() -> draft.selectedText
                    draft != null -> "Region selected"
                    mode == PdfHighlightMode.TEXT -> "Drag across text"
                    else -> "Drag to select box"
                }
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelSmall,
                    color = pageMutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                )

                IconButton(
                    onClick = onExit,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Exit highlight mode",
                        tint = pageMutedInk,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Bottom row: five colour swatches + draft actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HighlightColor.entries.forEach { color ->
                        val swatch = Color(if (isDarkTone) color.darkHex else color.lightHex)
                        val selected = color == activeColor
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) pageInk else pageInk.copy(alpha = 0.16f),
                                    shape = CircleShape
                                )
                                .clickable { onSelectColor(color) }
                                .semantics {
                                    contentDescription = "Select ${color.label} colour"
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF1F1B16),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                if (draft != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = onClearDraft,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Clear selection",
                                tint = pageMutedInk,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onAnnotateDraft,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EditNote,
                                contentDescription = "Add annotation",
                                tint = pageInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Button(
                            onClick = onSaveDraft,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(32.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Save", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Bottom sheet for saving an annotated PDF highlight or editing/deleting an existing one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfHighlightEditorSheet(
    title: String,
    excerptLabel: String,
    pageNumberOneBased: Int,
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
    var chosenColor by remember(excerptLabel, initialColor) { mutableStateOf(initialColor) }
    var annotationText by remember(excerptLabel, initialAnnotation) { mutableStateOf(initialAnnotation) }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = SolipageSerif),
                    color = pageInk
                )
                Text(
                    text = "Page $pageNumberOneBased",
                    style = MaterialTheme.typography.labelMedium,
                    color = pageMutedInk
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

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
                    text = excerptLabel,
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
