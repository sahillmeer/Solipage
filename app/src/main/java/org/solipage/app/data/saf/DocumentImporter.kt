package org.solipage.app.data.saf

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.cleanTitleFromFileName
import org.solipage.app.domain.stableCoverIndex

data class ImportedDocumentMeta(
    val contentUri: String,
    val title: String,
    val fileName: String,
    val format: DocumentFormat,
    val mimeType: String,
    val sizeBytes: Long,
    val coverHueIndex: Int
)

sealed class DocumentImportResult {
    data class Success(val meta: ImportedDocumentMeta) : DocumentImportResult()
    data class Failure(val reason: String) : DocumentImportResult()
}

/**
 * Reads metadata strictly through Android Storage Access Framework (SAF).
 * Never requests broad storage permissions.
 */
object DocumentImporter {
    val supportedMimeTypes: Array<String> = arrayOf(
        "application/pdf",
        "application/epub+zip",
        "text/plain",
        "text/markdown",
        "application/vnd.comicbook+zip",
        "application/x-cbz"
    )

    fun extractMetadataResult(context: Context, uri: Uri): DocumentImportResult {
        val resolver = context.contentResolver
        runCatching {
            resolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        val fallbackName = uri.lastPathSegment?.substringAfterLast('/') ?: "Untitled document"
        var queriedName: String? = null
        var sizeBytes = 0L

        val queryResult = runCatching {
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        queriedName = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    }
                }
            }
        }

        val typeResult = runCatching { resolver.getType(uri) }

        return classifyImport(
            uriString = uri.toString(),
            queriedDisplayName = queriedName,
            fallbackDisplayName = fallbackName,
            sizeBytes = sizeBytes,
            querySucceeded = queryResult.isSuccess,
            queryError = queryResult.exceptionOrNull(),
            mimeTypeResult = typeResult
        )
    }

    internal fun classifyImport(
        uriString: String,
        queriedDisplayName: String?,
        fallbackDisplayName: String,
        sizeBytes: Long,
        querySucceeded: Boolean,
        queryError: Throwable?,
        mimeTypeResult: Result<String?>
    ): DocumentImportResult {
        val typeError = mimeTypeResult.exceptionOrNull()
        // If both metadata query and MIME resolution failed, or the URI is unreadable/revoked,
        // refuse to guess or silently classify it as a valid PDF/EPUB.
        if (!querySucceeded && typeError != null) {
            return DocumentImportResult.Failure(
                typeError.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: queryError?.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Document is unreadable or access was denied."
            )
        }
        val rawMime = mimeTypeResult.getOrNull()
        if (!querySucceeded && rawMime.isNullOrBlank()) {
            return DocumentImportResult.Failure(
                queryError?.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Document metadata could not be read."
            )
        }

        val displayName = queriedDisplayName?.takeIf { it.isNotBlank() } ?: fallbackDisplayName
        val mimeType = rawMime?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
        val format = if (querySucceeded || !rawMime.isNullOrBlank()) {
            DocumentFormat.fromMimeAndName(mimeType, displayName)
        } else {
            DocumentFormat.OTHER
        }
        val title = cleanTitleFromFileName(displayName)

        return DocumentImportResult.Success(
            ImportedDocumentMeta(
                contentUri = uriString,
                title = title,
                fileName = displayName,
                format = format,
                mimeType = mimeType,
                sizeBytes = sizeBytes.coerceAtLeast(0L),
                coverHueIndex = stableCoverIndex(title + displayName)
            )
        )
    }

    internal fun formatBatchImportMessage(importedCount: Int, failedCount: Int): String = when {
        importedCount > 0 && failedCount == 0 ->
            if (importedCount == 1) "Added 1 document to your library"
            else "Added $importedCount documents to your library"
        importedCount > 0 && failedCount > 0 ->
            if (importedCount == 1 && failedCount == 1) "Added 1 document; 1 could not be imported"
            else "Added $importedCount documents; $failedCount could not be imported"
        failedCount > 0 ->
            if (failedCount == 1) "Could not import the selected document"
            else "Could not import $failedCount selected documents"
        else -> ""
    }

    fun hasPersistedReadPermission(context: Context, uriString: String): Boolean {
        return runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.persistedUriPermissions.any { perm ->
                perm.uri == uri && perm.isReadPermission
            }
        }.getOrDefault(false)
    }
}
