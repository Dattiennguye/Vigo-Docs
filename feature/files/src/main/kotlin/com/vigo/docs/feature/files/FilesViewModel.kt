package com.vigo.docs.feature.files

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vigo.docs.domain.model.Document
import com.vigo.docs.domain.model.LibraryFilter
import com.vigo.docs.domain.model.LibraryQuery
import com.vigo.docs.domain.model.SortOrder
import com.vigo.docs.domain.repository.DocumentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface FilesEvent {
    data class Open(val id: Long) : FilesEvent
    data class ImportFailed(val count: Int) : FilesEvent
    data class Imported(val count: Int) : FilesEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FilesViewModel @Inject constructor(
    private val repo: DocumentRepository,
    private val pdfStudio: com.vigo.docs.domain.pdf.PdfStudio,
    savedState: SavedStateHandle,
) : ViewModel() {

    private val _query = MutableStateFlow(
        LibraryQuery(
            filter = savedState.get<String>("filter")?.let { runCatching { LibraryFilter.valueOf(it) }.getOrNull() } ?: LibraryFilter.ALL,
        ),
    )
    val query: StateFlow<LibraryQuery> = _query.asStateFlow()

    val documents: StateFlow<List<Document>?> = _query
        .flatMapLatest { repo.observeLibrary(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _selection = MutableStateFlow<Set<Long>>(emptySet())
    val selection: StateFlow<Set<Long>> = _selection.asStateFlow()

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    private val _events = Channel<FilesEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun setFilter(f: LibraryFilter) { _query.update { it.copy(filter = f) }; clearSelection() }
    fun setSearch(s: String) = _query.update { it.copy(search = s) }
    fun setSort(s: SortOrder) = _query.update { it.copy(sort = s) }

    fun toggleSelect(id: Long) = _selection.update { if (id in it) it - id else it + id }
    fun selectAll() { _selection.value = documents.value.orEmpty().map { it.id }.toSet() }
    fun clearSelection() { _selection.value = emptySet() }

    fun import(uris: List<Uri>) {
        viewModelScope.launch {
            _importing.value = true
            val r = repo.importUris(uris.map { it.toString() })
            _importing.value = false
            if (r.documentIds.size == 1) _events.send(FilesEvent.Open(r.documentIds.first()))
            else if (r.documentIds.size > 1) _events.send(FilesEvent.Imported(r.documentIds.size))
            if (r.failures > 0) _events.send(FilesEvent.ImportFailed(r.failures))
        }
    }

    fun rename(id: Long, name: String) = viewModelScope.launch { repo.rename(id, name) }
    fun setFavorite(ids: Collection<Long>, fav: Boolean) = viewModelScope.launch { repo.setFavorite(ids, fav); clearSelection() }
    fun trash(ids: Collection<Long>) = viewModelScope.launch { repo.moveToTrash(ids); clearSelection() }
    fun restore(ids: Collection<Long>) = viewModelScope.launch { repo.restore(ids); clearSelection() }
    fun mergePdfs(ids: List<Long>, name: String) = viewModelScope.launch {
        _importing.value = true
        val r = runCatching { pdfStudio.merge(ids, name) }
        _importing.value = false
        clearSelection()
        r.onSuccess { _events.send(FilesEvent.Open(it)) }.onFailure { _events.send(FilesEvent.ImportFailed(ids.size)) }
    }

    fun removeForever(ids: Collection<Long>) = viewModelScope.launch { repo.removePermanently(ids); clearSelection() }
}
