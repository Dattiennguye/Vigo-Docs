package com.vigo.docs.data.repo

import com.vigo.docs.data.db.HistoryDao
import com.vigo.docs.data.db.HistoryEntity
import com.vigo.docs.domain.model.HistoryAction
import com.vigo.docs.domain.model.HistoryEntry
import com.vigo.docs.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HistoryRepositoryImpl @Inject constructor(
    private val dao: HistoryDao,
) : HistoryRepository {
    override fun observe(limit: Int): Flow<List<HistoryEntry>> = dao.observe(limit).map { l -> l.map { it.toDomain() } }

    override suspend fun log(documentId: Long?, documentName: String, action: HistoryAction) {
        dao.insert(HistoryEntity(documentId = documentId, documentName = documentName, action = action.name, createdAt = System.currentTimeMillis()))
        dao.trim(KEEP)
    }

    override suspend fun clear() = dao.clear()

    companion object { private const val KEEP = 2000 }
}
