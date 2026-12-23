package org.solipage.app.data.epub

/**
 * Typed failure states for opening EPUB publications via Readium 3.1.2.
 * Mirrors [org.solipage.app.data.pdf.PdfOpenError] conventions.
 */
sealed class EpubOpenError(
    val title: String,
    val message: String,
    val canRetry: Boolean = false
) {
    data object MissingUri : EpubOpenError(
        title = "Missing file reference",
        message = "This entry does not have a valid file address. Remove it and import the book again."
    )

    data object PermissionDenied : EpubOpenError(
        title = "Access unavailable",
        message = "Solipage no longer has permission to read this file. Re-import it from your library to restore access.",
        canRetry = true
    )

    data object FileNotFound : EpubOpenError(
        title = "Document not found",
        message = "The original file may have been moved or deleted from your device."
    )

    data object DrmProtected : EpubOpenError(
        title = "Protected EPUB",
        message = "DRM-protected EPUB files cannot be opened in Solipage."
    )

    data object UnsupportedFormat : EpubOpenError(
        title = "Unsupported format",
        message = "This file is not a supported EPUB 2 or EPUB 3 publication."
    )

    data object InvalidOrCorrupt : EpubOpenError(
        title = "Unable to open EPUB",
        message = "This EPUB archive could not be parsed or may be damaged."
    )

    data object NetworkDisabled : EpubOpenError(
        title = "Offline only",
        message = "Remote publications cannot be loaded because Solipage operates strictly offline."
    )

    data object OutOfMemory : EpubOpenError(
        title = "Insufficient memory",
        message = "This publication is too large to open in available memory right now.",
        canRetry = true
    )

    data object UnreadableStream : EpubOpenError(
        title = "Unreadable file",
        message = "Android's file provider did not supply a readable document stream.",
        canRetry = true
    )

    data class Unknown(val detail: String?) : EpubOpenError(
        title = "Could not open EPUB",
        message = detail?.takeIf { it.isNotBlank() }
            ?: "An unexpected error occurred while opening this EPUB.",
        canRetry = true
    )
}
