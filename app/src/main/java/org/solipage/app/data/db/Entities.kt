package org.solipage.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "documents",
    indices = [Index(value = ["contentUri"], unique = true)]
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contentUri: String,
    val title: String,
    val fileName: String,
    val format: String,
    val mimeType: String,
    val sizeBytes: Long,
    val addedAtMillis: Long,
    val lastOpenedAtMillis: Long? = null,
    val lastPage: Int = 1,
    val totalPages: Int? = null,
    val coverHueIndex: Int = 0,
    val lastLocatorJson: String? = null,
    val readingProgression: Float? = null
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val createdAtMillis: Long
)

@Entity(
    tableName = "collection_document_cross_ref",
    primaryKeys = ["collectionId", "documentId"],
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("documentId")]
)
data class CollectionDocumentCrossRef(
    val collectionId: Long,
    val documentId: Long,
    val addedAtMillis: Long
)

@Entity(
    tableName = "notes",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("documentId")]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long? = null,
    val kind: String,
    val excerpt: String = "",
    val body: String,
    val pageLabel: String = "",
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "reading_sessions",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("documentId"),
        Index("startedAtMillis")
    ]
)
data class ReadingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val startedAtMillis: Long,
    val durationSeconds: Long,
    val endedAtMillis: Long? = null,
    val format: String? = null,
    val startPage: Int? = null,
    val endPage: Int? = null,
    val pagesRead: Int? = null,
    val startProgression: Float? = null,
    val endProgression: Float? = null,
    val progressionDelta: Float? = null,
    @ColumnInfo(defaultValue = "0") val isActive: Int = 0
)

@Entity(
    tableName = "highlights",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("documentId"),
        Index("color"),
        Index(value = ["documentId", "pageIndex"])
    ]
)
data class HighlightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val format: String,
    val color: String,
    val selectedText: String,
    val annotation: String = "",
    val pageIndex: Int? = null,
    val rectsJson: String? = null,
    val locatorJson: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)
