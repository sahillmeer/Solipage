package org.solipage.app.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.solipage.app.data.db.CollectionDocumentCrossRef
import org.solipage.app.data.db.CollectionEntity
import org.solipage.app.data.db.DocumentEntity
import org.solipage.app.data.db.HighlightEntity
import org.solipage.app.data.db.HighlightWithDocumentRow
import org.solipage.app.data.db.NoteEntity
import org.solipage.app.data.db.ReadingSessionEntity
import org.solipage.app.data.db.SolipageDatabase
import org.solipage.app.data.epub.EpubProgressValidator
import org.solipage.app.data.saf.ImportedDocumentMeta
import org.solipage.app.data.stats.ReadingSessionSnapshot
import org.solipage.app.domain.CollectionItem
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.DocumentItem
import org.solipage.app.domain.HighlightColor
import org.solipage.app.domain.HighlightDuplicateGuard
import org.solipage.app.domain.HighlightItem
import org.solipage.app.domain.NoteItem
import org.solipage.app.domain.NoteKind
import org.solipage.app.domain.PdfHighlightRectCodec
import org.solipage.app.domain.PdfNormalizedRect
import org.solipage.app.domain.ReadingSessionItem

class SolipageRepository(private val database: SolipageDatabase) {
    private val documentDao = database.documentDao()
    private val collectionDao = database.collectionDao()
    private val noteDao = database.noteDao()
    private val activityDao = database.activityDao()
    private val highlightDao = database.highlightDao()

    val documents: Flow<List<DocumentItem>> = documentDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val collections: Flow<List<CollectionItem>> = combine(
        collectionDao.observeCollections(),
        collectionDao.observeCrossRefs(),
        documentDao.observeAll()
    ) { cols, refs, docs ->
        val docMap = docs.associateBy { it.id }
        val refsByCol = refs.groupBy { it.collectionId }
        cols.map { col ->
            val colRefs = refsByCol[col.id].orEmpty()
            val titles = colRefs.mapNotNull { docMap[it.documentId]?.title }.take(3)
            CollectionItem(
                id = col.id,
                name = col.name,
                description = col.description,
                createdAtMillis = col.createdAtMillis,
                documentCount = colRefs.size,
                previewTitles = titles
            )
        }
    }

    val collectionDocumentMap: Flow<Map<Long, Set<Long>>> = collectionDao.observeCrossRefs().map { refs ->
        refs.groupBy({ it.collectionId }, { it.documentId }).mapValues { it.value.toSet() }
    }

    val notes: Flow<List<NoteItem>> = noteDao.observeAllWithDocument().map { rows ->
        rows.map { row ->
            NoteItem(
                id = row.id,
                documentId = row.documentId,
                documentTitle = row.documentTitle,
                kind = runCatching { NoteKind.valueOf(row.kind) }.getOrDefault(NoteKind.NOTE),
                excerpt = row.excerpt,
                body = row.body,
                pageLabel = row.pageLabel,
                createdAtMillis = row.createdAtMillis,
                updatedAtMillis = row.updatedAtMillis
            )
        }
    }

    val readingSessions: Flow<List<ReadingSessionItem>> = activityDao.observeAllSessions().map { rows ->
        rows.map { row ->
            val resolvedFormat = row.format
                ?.let { runCatching { DocumentFormat.valueOf(it) }.getOrNull() }
                ?: runCatching { DocumentFormat.valueOf(row.documentFormat) }.getOrDefault(DocumentFormat.OTHER)
            ReadingSessionItem(
                id = row.id,
                documentId = row.documentId,
                documentTitle = row.documentTitle,
                documentFormat = resolvedFormat,
                startedAtMillis = row.startedAtMillis,
                durationSeconds = row.durationSeconds.coerceAtLeast(0L),
                endedAtMillis = row.endedAtMillis,
                startPage = row.startPage,
                endPage = row.endPage,
                pagesRead = row.pagesRead,
                startProgression = row.startProgression,
                endProgression = row.endProgression,
                progressionDelta = row.progressionDelta,
                isActive = row.isActive == 1
            )
        }
    }

    val highlights: Flow<List<HighlightItem>> = highlightDao.observeAllWithDocument().map { rows ->
        rows.mapNotNull { it.toDomainOrNull() }
    }

    fun observeHighlightsForDocument(documentId: Long): Flow<List<HighlightItem>> {
        return highlightDao.observeByDocument(documentId).map { list ->
            list.mapNotNull { it.toDomainOrNull() }
        }
    }

    suspend fun importDocument(meta: ImportedDocumentMeta): Long {
        val existing = documentDao.getByUri(meta.contentUri)
        if (existing != null) return existing.id
        return documentDao.insert(
            DocumentEntity(
                contentUri = meta.contentUri,
                title = meta.title,
                fileName = meta.fileName,
                format = meta.format.name,
                mimeType = meta.mimeType,
                sizeBytes = meta.sizeBytes,
                addedAtMillis = System.currentTimeMillis(),
                coverHueIndex = meta.coverHueIndex
            )
        )
    }

    suspend fun markDocumentOpened(documentId: Long) {
        documentDao.markOpened(documentId, System.currentTimeMillis())
    }

    suspend fun updateReadingProgress(documentId: Long, lastPage: Int, totalPages: Int) {
        if (totalPages <= 0) return
        val clamped = lastPage.coerceIn(1, totalPages)
        documentDao.updateReadingProgress(documentId, clamped, totalPages)
    }

    /**
     * Persists a validated EPUB Readium Locator JSON string and optional normalized progression
     * (`0.0..1.0`). Rejects malformed locator JSON or invalid progression values without
     * modifying the database or fabricating progress.
     *
     * @return `true` if persisted, `false` if rejected by validation.
     */
    suspend fun updateEpubProgress(
        documentId: Long,
        locatorJson: String?,
        progression: Float?
    ): Boolean {
        if (!EpubProgressValidator.hasValidLocatorStructure(locatorJson)) return false
        if (progression != null && !EpubProgressValidator.isValidProgression(progression)) return false
        documentDao.updateEpubProgress(documentId, locatorJson!!.trim(), progression)
        return true
    }

    suspend fun deleteDocument(documentId: Long) {
        documentDao.deleteById(documentId)
    }

    suspend fun createCollection(name: String, description: String): Long {
        return collectionDao.insert(
            CollectionEntity(
                name = name.trim(),
                description = description.trim(),
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCollection(collectionId: Long) {
        collectionDao.deleteById(collectionId)
    }

    suspend fun toggleDocumentInCollection(collectionId: Long, documentId: Long, isMember: Boolean) {
        if (isMember) {
            collectionDao.removeDocumentFromCollection(collectionId, documentId)
        } else {
            collectionDao.addDocumentToCollection(
                CollectionDocumentCrossRef(
                    collectionId = collectionId,
                    documentId = documentId,
                    addedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun addNote(
        documentId: Long?,
        kind: NoteKind,
        excerpt: String,
        body: String,
        pageLabel: String
    ): Long {
        val now = System.currentTimeMillis()
        return noteDao.insert(
            NoteEntity(
                documentId = documentId,
                kind = kind.name,
                excerpt = excerpt.trim(),
                body = body.trim(),
                pageLabel = pageLabel.trim(),
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun deleteNote(noteId: Long) {
        noteDao.deleteById(noteId)
    }

    suspend fun recordReadingSession(documentId: Long, startedAtMillis: Long, durationSeconds: Long) {
        if (durationSeconds < 3L) return
        activityDao.insert(
            ReadingSessionEntity(
                documentId = documentId,
                startedAtMillis = startedAtMillis,
                durationSeconds = durationSeconds,
                endedAtMillis = startedAtMillis + durationSeconds * 1000L,
                isActive = 0
            )
        )
    }

    /**
     * Inserts a new live reading session row marked `isActive = 1` so unexpected process death
     * can recover its last checkpointed duration and progress cleanly.
     */
    suspend fun startReadingSession(snapshot: ReadingSessionSnapshot): Long {
        return activityDao.insert(
            ReadingSessionEntity(
                documentId = snapshot.documentId,
                startedAtMillis = snapshot.startedAtMillis,
                durationSeconds = snapshot.durationSeconds.coerceAtLeast(0L),
                endedAtMillis = snapshot.endedAtMillis,
                format = snapshot.format.name,
                startPage = snapshot.startPage,
                endPage = snapshot.endPage,
                pagesRead = snapshot.pagesRead,
                startProgression = snapshot.startProgression,
                endProgression = snapshot.endProgression,
                progressionDelta = snapshot.progressionDelta,
                isActive = 1
            )
        )
    }

    suspend fun checkpointReadingSession(sessionId: Long, snapshot: ReadingSessionSnapshot) {
        if (sessionId <= 0L) return
        activityDao.updateSession(
            id = sessionId,
            durationSeconds = snapshot.durationSeconds.coerceAtLeast(0L),
            endedAtMillis = snapshot.endedAtMillis,
            endPage = snapshot.endPage,
            pagesRead = snapshot.pagesRead,
            endProgression = snapshot.endProgression,
            progressionDelta = snapshot.progressionDelta,
            isActive = 1
        )
    }

    suspend fun finalizeReadingSession(sessionId: Long, snapshot: ReadingSessionSnapshot?) {
        if (sessionId <= 0L) return
        if (snapshot == null || snapshot.durationSeconds < 3L) {
            activityDao.deleteById(sessionId)
        } else {
            activityDao.updateSession(
                id = sessionId,
                durationSeconds = snapshot.durationSeconds.coerceAtLeast(0L),
                endedAtMillis = snapshot.endedAtMillis,
                endPage = snapshot.endPage,
                pagesRead = snapshot.pagesRead,
                endProgression = snapshot.endProgression,
                progressionDelta = snapshot.progressionDelta,
                isActive = 0
            )
        }
    }

    /**
     * Recovers any sessions left marked `isActive = 1` after an unexpected process termination.
     * Sessions with at least 3 seconds checkpointed are finalized; shorter glitches are deleted.
     */
    suspend fun recoverStaleActiveSessions() {
        val active = activityDao.getActiveSessions()
        for (session in active) {
            if (session.durationSeconds < 3L) {
                activityDao.deleteById(session.id)
            } else {
                activityDao.updateSession(
                    id = session.id,
                    durationSeconds = session.durationSeconds,
                    endedAtMillis = session.endedAtMillis ?: (session.startedAtMillis + session.durationSeconds * 1000L),
                    endPage = session.endPage,
                    pagesRead = session.pagesRead,
                    endProgression = session.endProgression,
                    progressionDelta = session.progressionDelta,
                    isActive = 0
                )
            }
        }
    }

    suspend fun clearReadingHistory() {
        activityDao.clearAll()
    }

    /**
     * Inserts a validated PDF highlight (supports both native text selection and manual region highlights).
     * Returns the inserted row ID, or `null` if validation fails.
     */
    suspend fun addPdfHighlight(
        documentId: Long,
        pageIndex: Int,
        rects: List<PdfNormalizedRect>,
        color: HighlightColor,
        selectedText: String,
        annotation: String = ""
    ): Long? {
        if (pageIndex < 0) return null
        val encodedRects = PdfHighlightRectCodec.encode(rects) ?: return null
        val cleanText = selectedText.trim()
        val cleanAnnotation = annotation.trim()
        val existing = highlightDao.getByDocument(documentId)
            .mapNotNull { it.toDomainOrNull() }
            .find {
                HighlightDuplicateGuard.matchesPdf(
                    existing = it,
                    documentId = documentId,
                    pageIndex = pageIndex,
                    rects = rects,
                    selectedText = cleanText
                )
            }
        if (existing != null) {
            if (existing.color != color || (cleanAnnotation.isNotEmpty() && existing.annotation != cleanAnnotation)) {
                updateHighlight(
                    highlightId = existing.id,
                    color = color,
                    annotation = cleanAnnotation.ifEmpty { existing.annotation }
                )
            }
            return existing.id
        }
        val now = System.currentTimeMillis()
        return highlightDao.insert(
            HighlightEntity(
                documentId = documentId,
                format = DocumentFormat.PDF.name,
                color = color.name,
                selectedText = cleanText,
                annotation = cleanAnnotation,
                pageIndex = pageIndex,
                rectsJson = encodedRects,
                locatorJson = null,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    /**
     * Inserts a validated EPUB highlight anchored by a Readium `Locator` JSON string.
     * Returns the inserted row ID, or `null` if validation fails.
     */
    suspend fun addEpubHighlight(
        documentId: Long,
        locatorJson: String?,
        color: HighlightColor,
        selectedText: String,
        annotation: String = ""
    ): Long? {
        if (!EpubProgressValidator.hasValidLocatorStructure(locatorJson)) return null
        val cleanText = selectedText.trim()
        if (cleanText.isEmpty()) return null
        val cleanLocator = locatorJson!!.trim()
        val cleanAnnotation = annotation.trim()
        val existing = highlightDao.getByDocument(documentId)
            .mapNotNull { it.toDomainOrNull() }
            .find {
                HighlightDuplicateGuard.matchesEpub(
                    existing = it,
                    documentId = documentId,
                    locatorJson = cleanLocator,
                    selectedText = cleanText
                )
            }
        if (existing != null) {
            if (existing.color != color || (cleanAnnotation.isNotEmpty() && existing.annotation != cleanAnnotation)) {
                updateHighlight(
                    highlightId = existing.id,
                    color = color,
                    annotation = cleanAnnotation.ifEmpty { existing.annotation }
                )
            }
            return existing.id
        }
        val now = System.currentTimeMillis()
        return highlightDao.insert(
            HighlightEntity(
                documentId = documentId,
                format = DocumentFormat.EPUB.name,
                color = color.name,
                selectedText = cleanText,
                annotation = cleanAnnotation,
                pageIndex = null,
                rectsJson = null,
                locatorJson = cleanLocator,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun updateHighlight(
        highlightId: Long,
        color: HighlightColor,
        annotation: String
    ) {
        highlightDao.updateColorAndAnnotation(
            id = highlightId,
            color = color.name,
            annotation = annotation.trim(),
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    suspend fun deleteHighlight(highlightId: Long) {
        highlightDao.deleteById(highlightId)
    }

    private fun HighlightEntity.toDomainOrNull(): HighlightItem? {
        val docFormat = runCatching { DocumentFormat.valueOf(format) }.getOrNull() ?: return null
        val rects = if (docFormat == DocumentFormat.PDF) {
            PdfHighlightRectCodec.decodeOrNull(rectsJson) ?: return null
        } else {
            emptyList()
        }
        if (docFormat == DocumentFormat.PDF && (pageIndex == null || pageIndex < 0)) return null
        if (docFormat == DocumentFormat.EPUB && !EpubProgressValidator.hasValidLocatorStructure(locatorJson)) {
            return null
        }
        return HighlightItem(
            id = id,
            documentId = documentId,
            documentTitle = null,
            format = docFormat,
            color = HighlightColor.fromNameOrDefault(color),
            selectedText = selectedText,
            annotation = annotation,
            pageIndex = pageIndex,
            rects = rects,
            locatorJson = locatorJson,
            createdAtMillis = createdAtMillis,
            updatedAtMillis = updatedAtMillis
        )
    }

    private fun HighlightWithDocumentRow.toDomainOrNull(): HighlightItem? {
        val docFormat = runCatching { DocumentFormat.valueOf(format) }.getOrNull() ?: return null
        val rects = if (docFormat == DocumentFormat.PDF) {
            PdfHighlightRectCodec.decodeOrNull(rectsJson) ?: return null
        } else {
            emptyList()
        }
        if (docFormat == DocumentFormat.PDF && (pageIndex == null || pageIndex < 0)) return null
        if (docFormat == DocumentFormat.EPUB && !EpubProgressValidator.hasValidLocatorStructure(locatorJson)) {
            return null
        }
        return HighlightItem(
            id = id,
            documentId = documentId,
            documentTitle = documentTitle,
            format = docFormat,
            color = HighlightColor.fromNameOrDefault(color),
            selectedText = selectedText,
            annotation = annotation,
            pageIndex = pageIndex,
            rects = rects,
            locatorJson = locatorJson,
            createdAtMillis = createdAtMillis,
            updatedAtMillis = updatedAtMillis
        )
    }

    private fun DocumentEntity.toDomain(): DocumentItem = DocumentItem(
        id = id,
        contentUri = contentUri,
        title = title,
        fileName = fileName,
        format = runCatching { DocumentFormat.valueOf(format) }.getOrDefault(DocumentFormat.OTHER),
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        addedAtMillis = addedAtMillis,
        lastOpenedAtMillis = lastOpenedAtMillis,
        lastPage = lastPage,
        totalPages = totalPages,
        coverHueIndex = coverHueIndex,
        lastLocatorJson = lastLocatorJson?.takeIf { EpubProgressValidator.hasValidLocatorStructure(it) },
        readingProgression = EpubProgressValidator.sanitizeProgression(readingProgression)
    )
}
