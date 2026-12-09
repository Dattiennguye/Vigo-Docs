package com.vigo.docs.data.repo

import com.vigo.docs.data.db.DocumentEntity
import com.vigo.docs.data.db.HistoryEntity
import com.vigo.docs.domain.model.DocFormat
import com.vigo.docs.domain.model.DocSource
import com.vigo.docs.domain.model.Document
import com.vigo.docs.domain.model.HistoryAction
import com.vigo.docs.domain.model.HistoryEntry
import com.vigo.docs.domain.model.PdfKind

private inline fun <reified T : Enum<T>> enumOr(value: String, default: T): T =
    runCatching { enumValueOf<T>(value) }.getOrDefault(default)

internal fun DocumentEntity.toDomain() = Document(
    id = id,
    name = name,
    originalName = originalName,
    uri = uri,
    mimeType = mimeType,
    format = enumOr(format, DocFormat.UNKNOWN),
    fileSize = fileSize,
    pageCount = pageCount,
    pdfKind = enumOr(pdfKind, PdfKind.UNKNOWN),
    source = enumOr(source, DocSource.IMPORTED),
    createdAt = createdAt,
    updatedAt = updatedAt,
    lastOpenedAt = lastOpenedAt,
    lastPage = lastPage,
    isFavorite = isFavorite,
    deletedAt = deletedAt,
    thumbnailPath = thumbnailPath,
)

internal fun HistoryEntity.toDomain() = HistoryEntry(
    id = id,
    documentId = documentId,
    documentName = documentName,
    action = enumOr(action, HistoryAction.OPEN),
    createdAt = createdAt,
)
