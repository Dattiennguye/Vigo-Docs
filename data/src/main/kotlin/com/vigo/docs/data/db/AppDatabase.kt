package com.vigo.docs.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DocumentEntity::class, HistoryEntity::class, OcrResultEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun historyDao(): HistoryDao
    abstract fun ocrResultDao(): OcrResultDao

    companion object {
        /** v1 → v2: thêm bảng kết quả OCR. Giữ nguyên dữ liệu thư viện cũ. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ocr_results` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`source_document_id` INTEGER, " +
                        "`json_path` TEXT NOT NULL, " +
                        "`page_count` INTEGER NOT NULL, " +
                        "`confidence` REAL NOT NULL, " +
                        "`thumbnail_path` TEXT, " +
                        "`created_at` INTEGER NOT NULL, " +
                        "`updated_at` INTEGER NOT NULL)",
                )
            }
        }
    }
}
