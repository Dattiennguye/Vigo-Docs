package com.vigo.docs.data.di

import android.content.Context
import androidx.room.Room
import com.vigo.docs.data.db.AppDatabase
import com.vigo.docs.data.db.DocumentDao
import com.vigo.docs.data.db.HistoryDao
import com.vigo.docs.data.db.OcrResultDao
import com.vigo.docs.data.ocr.OcrExporterImpl
import com.vigo.docs.data.ocr.OcrJobsImpl
import com.vigo.docs.data.ocr.OcrRepositoryImpl
import com.vigo.docs.domain.ocr.OcrExporter
import com.vigo.docs.domain.ocr.OcrJobs
import com.vigo.docs.domain.ocr.OcrRepository
import com.vigo.docs.data.repo.DocumentRepositoryImpl
import com.vigo.docs.data.repo.HistoryRepositoryImpl
import com.vigo.docs.data.repo.SettingsRepositoryImpl
import com.vigo.docs.domain.repository.DocumentRepository
import com.vigo.docs.domain.repository.HistoryRepository
import com.vigo.docs.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDb(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "vigo_docs.db")
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .build()

    @Provides fun documentDao(db: AppDatabase): DocumentDao = db.documentDao()
    @Provides fun historyDao(db: AppDatabase): HistoryDao = db.historyDao()
    @Provides fun ocrDao(db: AppDatabase): OcrResultDao = db.ocrResultDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun documents(impl: DocumentRepositoryImpl): DocumentRepository
    @Binds abstract fun history(impl: HistoryRepositoryImpl): HistoryRepository
    @Binds abstract fun settings(impl: SettingsRepositoryImpl): SettingsRepository
    @Binds abstract fun ocr(impl: OcrRepositoryImpl): OcrRepository
    @Binds abstract fun ocrJobs(impl: OcrJobsImpl): OcrJobs
    @Binds abstract fun exporter(impl: OcrExporterImpl): OcrExporter
    @Binds abstract fun translateJobs(impl: com.vigo.docs.data.translate.TranslateJobsImpl): com.vigo.docs.domain.translate.TranslateJobs
    @Binds abstract fun translationEngine(impl: com.vigo.docs.services.translate.MlKitTranslationEngine): com.vigo.docs.domain.translate.TranslationEngine
    @Binds abstract fun convertJobs(impl: com.vigo.docs.data.convert.ConvertJobsImpl): com.vigo.docs.domain.convert.ConvertJobs
    @Binds abstract fun pdfStudio(impl: com.vigo.docs.data.pdf.PdfStudioImpl): com.vigo.docs.domain.pdf.PdfStudio
    @Binds abstract fun scans(impl: com.vigo.docs.data.ocr.ScanRepositoryImpl): com.vigo.docs.domain.ocr.ScanRepository
}
