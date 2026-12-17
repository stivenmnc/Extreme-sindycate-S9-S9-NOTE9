package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PackageRecordEntity::class,
        OperationLogEntity::class,
        DownloadItemEntity::class,
        SourceEntryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun packageDao(): PackageDao
    abstract fun operationLogDao(): OperationLogDao
    abstract fun downloadDao(): DownloadDao
    abstract fun sourceDao(): SourceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `download_items` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `name` TEXT NOT NULL,
                        `compatibleModelsCsv` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `version` TEXT NOT NULL,
                        `androidVersion` TEXT NOT NULL,
                        `bootloaderRequirement` TEXT NOT NULL,
                        `requiredBootloaderBit` INTEGER,
                        `cscInfo` TEXT NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `sourceName` TEXT NOT NULL,
                        `sourceUrl` TEXT NOT NULL,
                        `directDownloadUrl` TEXT,
                        `releaseDate` TEXT NOT NULL,
                        `publishedSha256` TEXT,
                        `computedSha256` TEXT,
                        `originKindName` TEXT NOT NULL,
                        `verificationStateName` TEXT NOT NULL,
                        `transferStatusName` TEXT NOT NULL,
                        `downloadedBytes` INTEGER NOT NULL,
                        `totalBytes` INTEGER NOT NULL,
                        `localFilePath` TEXT,
                        `linkHealthName` TEXT NOT NULL,
                        `stageNumberHint` INTEGER,
                        `isUnknownExecutable` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `source_entries` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `title` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `sourceTypeName` TEXT NOT NULL,
                        `priorityRank` INTEGER NOT NULL,
                        `linkHealthName` TEXT NOT NULL,
                        `httpStatusCode` INTEGER,
                        `lastCheckedMillis` INTEGER NOT NULL,
                        `provenanceNote` TEXT NOT NULL,
                        `isBuiltIn` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "extreme_root_manager.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
