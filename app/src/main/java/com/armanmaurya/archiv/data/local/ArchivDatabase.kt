package com.armanmaurya.archiv.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.armanmaurya.archiv.data.local.dao.DocumentDao
import com.armanmaurya.archiv.data.local.dao.DocumentHistoryDao
import com.armanmaurya.archiv.data.local.dao.DocumentTagDao
import com.armanmaurya.archiv.data.local.dao.TagDao
import com.armanmaurya.archiv.data.local.entities.DocumentEntity
import com.armanmaurya.archiv.data.local.entities.DocumentHistoryEntity
import com.armanmaurya.archiv.data.local.entities.DocumentTagEntity
import com.armanmaurya.archiv.data.local.entities.TagEntity


@Database(
    entities = [
        DocumentEntity::class,
        TagEntity::class,
        DocumentTagEntity::class,
        DocumentHistoryEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class ArchivDatabase : RoomDatabase() {

    abstract fun documentDao(): DocumentDao
    abstract fun tagDao(): TagDao
    abstract fun documentTagDao(): DocumentTagDao
    abstract fun documentHistoryDao(): DocumentHistoryDao

    companion object {
        @Volatile
        private var instance: ArchivDatabase? = null

        // v1 → v2: tags and document_tags (shipped in v0.2.x)
        private val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tags` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL" +
                    ")"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name` ON `tags` (`name`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `document_tags` (" +
                        "`documentId` TEXT NOT NULL, " +
                        "`tagId` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`documentId`, `tagId`), " +
                        "FOREIGN KEY(`documentId`) REFERENCES `documents`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE" +
                    ")"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_document_tags_documentId` ON `document_tags` (`documentId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_document_tags_tagId` ON `document_tags` (`tagId`)"
                )
            }
        }

        // v2 → v3: document_history for the Recents screen
        private val migration2To3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `document_history` (" +
                        "`uri` TEXT NOT NULL, " +
                        "`displayName` TEXT NOT NULL, " +
                        "`fileSizeBytes` INTEGER NOT NULL, " +
                        "`accessedAtMillis` INTEGER NOT NULL, " +
                        "`externalUri` TEXT, " +
                        "PRIMARY KEY(`uri`)" +
                    ")"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_document_history_accessedAtMillis` " +
                        "ON `document_history` (`accessedAtMillis`)"
                )
            }
        }

        // v3 → v4: store mimeType per document for multi-format support
        private val migration3To4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `documents` ADD COLUMN `mimeType` TEXT NOT NULL DEFAULT 'application/pdf'"
                )
            }
        }

        private val migrations: Array<Migration> = arrayOf(migration1To2, migration2To3, migration3To4)

        fun getInstance(context: Context): ArchivDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArchivDatabase::class.java,
                    "archiv.db"
                )
                    .addMigrations(*migrations)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
