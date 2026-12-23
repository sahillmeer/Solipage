package org.solipage.app.ui.screens.reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import org.solipage.app.data.epub.EpubHighlightDraft
import org.solipage.app.data.epub.EpubProgressValidator
import org.solipage.app.data.epub.EpubTocItem
import org.solipage.app.data.epub.EpubTocNavigator
import org.solipage.app.data.epub.EpubTypographySettings
import org.solipage.app.data.pdf.PdfHighlightDraft
import org.solipage.app.data.pdf.PdfHighlightMath
import org.solipage.app.domain.HighlightColor
import org.solipage.app.domain.HighlightItem
import org.solipage.app.domain.PdfNormalizedRect

/**
 * Isolated host for reader highlight, typography, and table-of-contents bottom sheets.
 * Keeps `ReaderScreen` concise, maintainable, and fast to compile.
 */
@Composable
internal fun ReaderOverlaySheets(
    docId: Long?,
    bookTitle: String,
    isEpubReady: Boolean,
    pageBackground: Color,
    pageInk: Color,
    pageMutedInk: Color,
    isDarkTone: Boolean,
    // EPUB highlight state
    epubActiveColor: HighlightColor = HighlightColor.AMBER,
    pendingEpubDraft: EpubHighlightDraft?,
    editingEpubHighlight: HighlightItem?,
    onSaveNewEpubHighlight: (documentId: Long, locatorJson: String, color: HighlightColor, selectedText: String, annotation: String) -> Unit,
    onDismissPendingEpubDraft: () -> Unit,
    onDismissEditingEpubHighlight: () -> Unit,
    // PDF highlight state
    pdfActiveColor: HighlightColor,
    pendingPdfDraft: PdfHighlightDraft?,
    editingPdfHighlight: HighlightItem?,
    onSaveNewPdfHighlight: (documentId: Long, pageIndex: Int, rects: List<PdfNormalizedRect>, color: HighlightColor, selectedText: String, annotation: String) -> Unit,
    onDismissPendingPdfDraft: () -> Unit,
    onDismissEditingPdfHighlight: () -> Unit,
    // Shared highlight mutations
    onUpdateHighlight: (highlightId: Long, color: HighlightColor, annotation: String) -> Unit,
    onDeleteHighlight: (highlightId: Long) -> Unit,
    // EPUB typography & TOC sheets
    epubTypographyOpen: Boolean,
    epubTypographySettings: EpubTypographySettings,
    onUpdateEpubTypography: (EpubTypographySettings) -> Unit,
    onDismissTypography: () -> Unit,
    epubTocOpen: Boolean,
    epubTocItems: List<EpubTocItem>,
    epubCurrentHref: String?,
    currentTocIndex: Int?,
    epubPreJumpLocatorJson: String?,
    onJumpToTocItem: (EpubTocItem) -> Unit,
    onReturnToLocator: (String) -> Unit,
    onDismissToc: () -> Unit,
    // Shared in-reader highlights list sheet (PDF + EPUB)
    highlightsSheetOpen: Boolean = false,
    bookHighlights: List<HighlightItem> = emptyList(),
    onJumpToHighlight: (HighlightItem) -> Unit = {},
    onEditHighlightFromList: (HighlightItem) -> Unit = {},
    onDismissHighlightsSheet: () -> Unit = {}
) {
    if (pendingEpubDraft != null && docId != null) {
        EpubHighlightEditorSheet(
            title = "New highlight",
            selectedText = pendingEpubDraft.selectedText,
            initialColor = epubActiveColor,
            initialAnnotation = "",
            isEditingExisting = false,
            pageBackground = pageBackground,
            pageInk = pageInk,
            pageMutedInk = pageMutedInk,
            isDarkTone = isDarkTone,
            onSave = { color, annotation ->
                onSaveNewEpubHighlight(docId, pendingEpubDraft.locatorJson, color, pendingEpubDraft.selectedText, annotation)
            },
            onDismiss = onDismissPendingEpubDraft
        )
    }

    if (editingEpubHighlight != null) {
        EpubHighlightEditorSheet(
            title = "Edit highlight",
            selectedText = editingEpubHighlight.selectedText,
            initialColor = editingEpubHighlight.color,
            initialAnnotation = editingEpubHighlight.annotation,
            isEditingExisting = true,
            pageBackground = pageBackground,
            pageInk = pageInk,
            pageMutedInk = pageMutedInk,
            isDarkTone = isDarkTone,
            onSave = { color, annotation ->
                onUpdateHighlight(editingEpubHighlight.id, color, annotation)
                onDismissEditingEpubHighlight()
            },
            onDelete = {
                onDeleteHighlight(editingEpubHighlight.id)
                onDismissEditingEpubHighlight()
            },
            onDismiss = onDismissEditingEpubHighlight
        )
    }

    if (pendingPdfDraft != null && docId != null) {
        val excerptLabel = pendingPdfDraft.selectedText.trim().ifEmpty {
            if (pendingPdfDraft.usedRegionFallback) {
                "Highlighted region (no text layer) · Page ${pendingPdfDraft.pageIndex + 1}"
            } else {
                "Highlighted region · Page ${pendingPdfDraft.pageIndex + 1}"
            }
        }
        PdfHighlightEditorSheet(
            title = "New highlight",
            excerptLabel = excerptLabel,
            pageNumberOneBased = pendingPdfDraft.pageIndex + 1,
            initialColor = pdfActiveColor,
            initialAnnotation = "",
            isEditingExisting = false,
            pageBackground = pageBackground,
            pageInk = pageInk,
            pageMutedInk = pageMutedInk,
            isDarkTone = isDarkTone,
            onSave = { color, annotation ->
                onSaveNewPdfHighlight(
                    docId,
                    pendingPdfDraft.pageIndex,
                    pendingPdfDraft.rects,
                    color,
                    pendingPdfDraft.selectedText,
                    annotation
                )
            },
            onDismiss = onDismissPendingPdfDraft
        )
    }

    if (editingPdfHighlight != null) {
        PdfHighlightEditorSheet(
            title = "Edit highlight",
            excerptLabel = PdfHighlightMath.displayLabel(editingPdfHighlight),
            pageNumberOneBased = editingPdfHighlight.pageNumberOneBased ?: 1,
            initialColor = editingPdfHighlight.color,
            initialAnnotation = editingPdfHighlight.annotation,
            isEditingExisting = true,
            pageBackground = pageBackground,
            pageInk = pageInk,
            pageMutedInk = pageMutedInk,
            isDarkTone = isDarkTone,
            onSave = { color, annotation ->
                onUpdateHighlight(editingPdfHighlight.id, color, annotation)
                onDismissEditingPdfHighlight()
            },
            onDelete = {
                onDeleteHighlight(editingPdfHighlight.id)
                onDismissEditingPdfHighlight()
            },
            onDismiss = onDismissEditingPdfHighlight
        )
    }

    if (epubTypographyOpen && isEpubReady) {
        EpubTypographySheet(
            settings = epubTypographySettings,
            pageBackground = pageBackground,
            pageInk = pageInk,
            pageMutedInk = pageMutedInk,
            onSettingsChanged = onUpdateEpubTypography,
            onDismiss = onDismissTypography
        )
    }

    if (epubTocOpen && isEpubReady) {
        EpubTocSheet(
            bookTitle = bookTitle,
            items = epubTocItems,
            currentChapterIndex = currentTocIndex,
            canReturnToPreviousPosition = epubPreJumpLocatorJson != null &&
                EpubProgressValidator.hasValidLocatorStructure(epubPreJumpLocatorJson),
            pageBackground = pageBackground,
            pageInk = pageInk,
            pageMutedInk = pageMutedInk,
            onSelectChapter = onJumpToTocItem,
            onPreviousChapter = {
                EpubTocNavigator.previousChapter(epubTocItems, epubCurrentHref)?.let(onJumpToTocItem)
            },
            onNextChapter = {
                EpubTocNavigator.nextChapter(epubTocItems, epubCurrentHref)?.let(onJumpToTocItem)
            },
            onReturnToPreviousPosition = {
                epubPreJumpLocatorJson?.let(onReturnToLocator)
            },
            onDismiss = onDismissToc
        )
    }

    if (highlightsSheetOpen && docId != null) {
        InReaderHighlightsSheet(
            documentId = docId,
            bookTitle = bookTitle,
            highlights = bookHighlights,
            pageBackground = pageBackground,
            pageInk = pageInk,
            pageMutedInk = pageMutedInk,
            isDarkTone = isDarkTone,
            onJumpToHighlight = onJumpToHighlight,
            onEditHighlight = onEditHighlightFromList,
            onDismiss = onDismissHighlightsSheet
        )
    }
}
