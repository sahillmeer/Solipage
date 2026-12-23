package org.solipage.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class NoteWithDocumentRow(
    val id: Long,
    val documentId: Long?,
    val documentTitle: String?,
    val kind: String,
    val excerpt: String,
    val body: String,
    val pageLabel: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

data class SessionWithDocumentRow(
    val id: Long,
    val documentId: Long,
    val documentTitle: String,
    val documentFormat: String,
    val startedAtMillis: Long,
    val durationSeconds: Long,
    val endedAtMillis: Long?,
    val format: String?,
    val startPage: Int?,
    val endPage: Int?,
    val pagesRead: Int?,
    val startProgression: Float?,
    val endProgression: Float?,
    val progressionDelta: Float?,
    val isActive: Int
)

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY addedAtMillis DESC")
    fun observeAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DocumentEntity?

    @Query("SELECT * FROM documents WHERE contentUri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): DocumentEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(document: DocumentEntity): Long

    @Query("UPDATE documents SET lastOpenedAtMillis = :timestamp WHERE id = :id")
    suspend fun markOpened(id: Long, timestamp: Long)

    @Query("UPDATE documents SET lastPage = :lastPage, totalPages = :totalPages WHERE id = :id")
    suspend fun updateReadingProgress(id: Long, lastPage: Int, totalPages: Int)

    @Query("UPDATE documents SET lastLocatorJson = :locatorJson, readingProgression = :progression WHERE id = :id")
    suspend fun updateEpubProgress(id: Long, locatorJson: String, progression: Float?)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY createdAtMillis DESC")
    fun observeCollections(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collection_document_cross_ref ORDER BY addedAtMillis DESC")
    fun observeCrossRefs(): Flow<List<CollectionDocumentCrossRef>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(collection: CollectionEntity): Long

    @Update
    suspend fun update(collection: CollectionEntity)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addDocumentToCollection(crossRef: CollectionDocumentCrossRef)

    @Query("DELETE FROM collection_document_cross_ref WHERE collectionId = :collectionId AND documentId = :documentId")
    suspend fun removeDocumentFromCollection(collectionId: Long, documentId: Long)
}

@Dao
interface NoteDao {
    @Query(
        """
        SELECT n.id, n.documentId, d.title AS documentTitle, n.kind, n.excerpt,
               n.body, n.pageLabel, n.createdAtMillis, n.updatedAtMillis
        FROM notes n
        LEFT JOIN documents d ON n.documentId = d.id
        ORDER BY n.updatedAtMillis DESC
        """
    )
    fun observeAllWithDocument(): Flow<List<NoteWithDocumentRow>>

    @Insert
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ActivityDao {
    @Query(
        """
        SELECT s.id, s.documentId, d.title AS documentTitle, d.format AS documentFormat,
               s.startedAtMillis, s.durationSeconds, s.endedAtMillis, s.format,
               s.startPage, s.endPage, s.pagesRead,
               s.startProgression, s.endProgression, s.progressionDelta, s.isActive
        FROM reading_sessions s
        INNER JOIN documents d ON s.documentId = d.id
        WHERE s.isActive = 0 OR s.durationSeconds >= 3
        ORDER BY s.startedAtMillis DESC
        """
    )
    fun observeAllSessions(): Flow<List<SessionWithDocumentRow>>

    @Query("SELECT * FROM reading_sessions WHERE isActive = 1")
    suspend fun getActiveSessions(): List<ReadingSessionEntity>

    @Insert
    suspend fun insert(session: ReadingSessionEntity): Long

    @Query(
        """
        UPDATE reading_sessions
        SET durationSeconds = :durationSeconds,
            endedAtMillis = :endedAtMillis,
            endPage = :endPage,
            pagesRead = :pagesRead,
            endProgression = :endProgression,
            progressionDelta = :progressionDelta,
            isActive = :isActive
        WHERE id = :id
        """
    )
    suspend fun updateSession(
        id: Long,
        durationSeconds: Long,
        endedAtMillis: Long?,
        endPage: Int?,
        pagesRead: Int?,
        endProgression: Float?,
        progressionDelta: Float?,
        isActive: Int
    )

    @Query("DELETE FROM reading_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM reading_sessions")
    suspend fun clearAll()
}

data class HighlightWithDocumentRow(
    val id: Long,
    val documentId: Long,
    val documentTitle: String?,
    val format: String,
    val color: String,
    val selectedText: String,
    val annotation: String,
    val pageIndex: Int?,
    val rectsJson: String?,
    val locatorJson: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Dao
interface HighlightDao {
    @Query(
        """
        SELECT h.id, h.documentId, d.title AS documentTitle, h.format, h.color,
               h.selectedText, h.annotation, h.pageIndex, h.rectsJson, h.locatorJson,
               h.createdAtMillis, h.updatedAtMillis
        FROM highlights h
        LEFT JOIN documents d ON h.documentId = d.id
        ORDER BY h.updatedAtMillis DESC
        """
    )
    fun observeAllWithDocument(): Flow<List<HighlightWithDocumentRow>>

    @Query("SELECT * FROM highlights WHERE documentId = :documentId ORDER BY pageIndex ASC, createdAtMillis ASC")
    fun observeByDocument(documentId: Long): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights WHERE documentId = :documentId ORDER BY pageIndex ASC, createdAtMillis ASC")
    suspend fun getByDocument(documentId: Long): List<HighlightEntity>

    @Query("SELECT * FROM highlights WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): HighlightEntity?

    @Insert
    suspend fun insert(highlight: HighlightEntity): Long

    @Query("UPDATE highlights SET color = :color, annotation = :annotation, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun updateColorAndAnnotation(
        id: Long,
        color: String,
        annotation: String,
        updatedAtMillis: Long
    )

    @Query("DELETE FROM highlights WHERE id = :id")
    suspend fun deleteById(id: Long)
}
