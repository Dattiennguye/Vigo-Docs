package com.vigo.docs.data.di

import android.content.Context
import androidx.room.Room
import com.vigo.docs.data.db.AppDatabase
import com.vigo.docs.data.db.DocumentDao
import com.vigo.docs.data.db.HistoryDao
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
        Room.databaseBuilder(context, AppDatabase::class.java, "vigo_docs.db").build()

    @Provides fun documentDao(db: AppDatabase): DocumentDao = db.documentDao()
    @Provides fun historyDao(db: AppDatabase): HistoryDao = db.historyDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun documents(impl: DocumentRepositoryImpl): DocumentRepository
    @Binds abstract fun history(impl: HistoryRepositoryImpl): HistoryRepository
    @Binds abstract fun settings(impl: SettingsRepositoryImpl): SettingsRepository
}
