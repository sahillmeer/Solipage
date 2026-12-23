package org.solipage.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DocumentEntity::class,
        CollectionEntity::class,
        CollectionDocumentCrossRef::class,
        NoteEntity::class,
        ReadingSessionEntity::class,
        HighlightEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class SolipageDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun collectionDao(): CollectionDao
    abstract fun noteDao(): NoteDao
    abstract fun activityDao(): ActivityDao
    abstract fun highlightDao(): HighlightDao

    companion object {
        internal const val SQL_ADD_LAST_LOCATOR_JSON =
            "ALTER TABLE `documents` ADD COLUMN `lastLocatorJson` TEXT DEFAULT NULL"
        internal const val SQL_ADD_READING_PROGRESSION =
            "ALTER TABLE `documents` ADD COLUMN `readingProgression` REAL DEFAULT NULL"

        internal const val SQL_CREATE_HIGHLIGHTS_TABLE =
            "CREATE TABLE IF NOT EXISTS `highlights` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`documentId` INTEGER NOT NULL, " +
                "`format` TEXT NOT NULL, " +
                "`color` TEXT NOT NULL, " +
                "`selectedText` TEXT NOT NULL, " +
                "`annotation` TEXT NOT NULL, " +
                "`pageIndex` INTEGER, " +
                "`rectsJson` TEXT, " +
                "`locatorJson` TEXT, " +
                "`createdAtMillis` INTEGER NOT NULL, " +
                "`updatedAtMillis` INTEGER NOT NULL, " +
                "FOREIGN KEY(`documentId`) REFERENCES `documents`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        internal const val SQL_CREATE_HIGHLIGHTS_INDEX_DOCUMENT =
            "CREATE INDEX IF NOT EXISTS `index_highlights_documentId` ON `highlights` (`documentId`)"
        internal const val SQL_CREATE_HIGHLIGHTS_INDEX_COLOR =
            "CREATE INDEX IF NOT EXISTS `index_highlights_color` ON `highlights` (`color`)"
        internal const val SQL_CREATE_HIGHLIGHTS_INDEX_DOC_PAGE =
            "CREATE INDEX IF NOT EXISTS `index_highlights_documentId_pageIndex` ON `highlights` (`documentId`, `pageIndex`)"

        internal const val SQL_SESSION_ADD_ENDED_AT =
            "ALTER TABLE `reading_sessions` ADD COLUMN `endedAtMillis` INTEGER DEFAULT NULL"
        internal const val SQL_SESSION_ADD_FORMAT =
            "ALTER TABLE `reading_sessions` ADD COLUMN `format` TEXT DEFAULT NULL"
        internal const val SQL_SESSION_ADD_START_PAGE =
            "ALTER TABLE `reading_sessions` ADD COLUMN `startPage` INTEGER DEFAULT NULL"
        internal const val SQL_SESSION_ADD_END_PAGE =
            "ALTER TABLE `reading_sessions` ADD COLUMN `endPage` INTEGER DEFAULT NULL"
        internal const val SQL_SESSION_ADD_PAGES_READ =
            "ALTER TABLE `reading_sessions` ADD COLUMN `pagesRead` INTEGER DEFAULT NULL"
        internal const val SQL_SESSION_ADD_START_PROG =
            "ALTER TABLE `reading_sessions` ADD COLUMN `startProgression` REAL DEFAULT NULL"
        internal const val SQL_SESSION_ADD_END_PROG =
            "ALTER TABLE `reading_sessions` ADD COLUMN `endProgression` REAL DEFAULT NULL"
        internal const val SQL_SESSION_ADD_PROG_DELTA =
            "ALTER TABLE `reading_sessions` ADD COLUMN `progressionDelta` REAL DEFAULT NULL"
        internal const val SQL_SESSION_ADD_IS_ACTIVE =
            "ALTER TABLE `reading_sessions` ADD COLUMN `isActive` INTEGER NOT NULL DEFAULT 0"
        internal const val SQL_CREATE_SESSIONS_INDEX_STARTED =
            "CREATE INDEX IF NOT EXISTS `index_reading_sessions_startedAtMillis` ON `reading_sessions` (`startedAtMillis`)"

        /**
         * Explicit lossless migration from v1 to v2 adding nullable EPUB progress columns.
         * Preserves all existing tables, rows, indices, and foreign keys.
         * Existing PDF records receive NULL for both columns.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(SQL_ADD_LAST_LOCATOR_JSON)
                db.execSQL(SQL_ADD_READING_PROGRESSION)
            }
        }

        /**
         * Explicit lossless migration from v2 to v3 creating the cross-format `highlights` table.
         * Leaves all existing tables (`documents`, `collections`, `collection_document_cross_ref`,
         * `notes`, `reading_sessions`) untouched.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(SQL_CREATE_HIGHLIGHTS_TABLE)
                db.execSQL(SQL_CREATE_HIGHLIGHTS_INDEX_DOCUMENT)
                db.execSQL(SQL_CREATE_HIGHLIGHTS_INDEX_COLOR)
                db.execSQL(SQL_CREATE_HIGHLIGHTS_INDEX_DOC_PAGE)
            }
        }

        /**
         * Explicit lossless migration from v3 to v4 extending `reading_sessions` with
         * end timestamp, format snapshot, PDF page / EPUB progression deltas, active
         * checkpoint flag (for safe process-death recovery), and `startedAtMillis` index.
         * Preserves all existing documents, collections, notes, highlights, and sessions.
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(SQL_SESSION_ADD_ENDED_AT)
                db.execSQL(SQL_SESSION_ADD_FORMAT)
                db.execSQL(SQL_SESSION_ADD_START_PAGE)
                db.execSQL(SQL_SESSION_ADD_END_PAGE)
                db.execSQL(SQL_SESSION_ADD_PAGES_READ)
                db.execSQL(SQL_SESSION_ADD_START_PROG)
                db.execSQL(SQL_SESSION_ADD_END_PROG)
                db.execSQL(SQL_SESSION_ADD_PROG_DELTA)
                db.execSQL(SQL_SESSION_ADD_IS_ACTIVE)
                db.execSQL(SQL_CREATE_SESSIONS_INDEX_STARTED)
            }
        }

        @Volatile
        private var instance: SolipageDatabase? = null

        fun getInstance(context: Context): SolipageDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SolipageDatabase::class.java,
                    "solipage.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
