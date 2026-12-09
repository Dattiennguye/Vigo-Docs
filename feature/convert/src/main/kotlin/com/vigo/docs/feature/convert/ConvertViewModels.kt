package com.vigo.docs.feature.convert

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vigo.docs.domain.convert.ConversionType
import com.vigo.docs.domain.convert.ConvertInput
import com.vigo.docs.domain.convert.ConvertJob
import com.vigo.docs.domain.convert.ConvertJobs
import com.vigo.docs.domain.convert.ConvertOptions
import com.vigo.docs.domain.convert.ConvertRequest
import com.vigo.docs.domain.model.Document
import com.vigo.docs.domain.model.LibraryFilter
import com.vigo.docs.domain.model.LibraryQuery
import com.vigo.docs.domain.repository.DocumentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ConvertHomeViewModel @Inject constructor(
    savedState: SavedStateHandle,
    repo: DocumentRepository,
) : ViewModel() {
    val docId: Long? = savedState.get<String>("doc")?.toLongOrNull()?.takeIf { it > 0 }
    val document: StateFlow<Document?> = (docId?.let { repo.observeDocument(it) } ?: kotlinx.coroutines.flow.flowOf(null))
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

data class SetupUi(
    val inputs: List<Document> = emptyList(),
    val options: ConvertOptions = ConvertOptions(),
    val outputName: String = "",
    val treeUri: Uri? = null,
    val importing: Boolean = false,
    val rejected: Int = 0,
)

@HiltViewModel
class ConvertSetupViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: DocumentRepository,
    private val jobs: ConvertJobs,
) : ViewModel() {
    val type: ConversionType = ConversionType.valueOf(savedState.get<String>("type") ?: ConversionType.IMAGES_TO_PDF.name)
    private val initialDoc: Long? = savedState.get<String>("doc")?.toLongOrNull()?.takeIf { it > 0 }

    private val _ui = MutableStateFlow(SetupUi())
    val ui: StateFlow<SetupUi> = _ui.asStateFlow()

    /** Tài liệu trong thư viện phù hợp với kiểu chuyển đổi này. */
    val candidates: StateFlow<List<Document>> = repo.observeLibrary(LibraryQuery(LibraryFilter.ALL))
        .map { l -> l.filter { type.accepts(it.format) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        initialDoc?.let { id -> viewModelScope.launch { repo.getDocument(id)?.let { add(listOf(it)) } } }
    }

    private fun add(docs: List<Document>) {
        val ok = docs.filter { type.accepts(it.format) }
        _ui.update { s ->
            val all = (s.inputs + ok).distinctBy { it.id }
            s.copy(
                inputs = all,
                rejected = docs.size - ok.size,
                outputName = s.outputName.ifEmpty { all.firstOrNull()?.name?.substringBeforeLast('.').orEmpty() },
            )
        }
    }

    fun addFromLibrary(ids: Set<Long>) = viewModelScope.launch { add(ids.mapNotNull { repo.getDocument(it) }) }

    fun addFromDevice(uris: List<Uri>) = viewModelScope.launch {
        _ui.update { it.copy(importing = true) }
        val r = repo.importUris(uris.map { it.toString() })
        add(r.documentIds.mapNotNull { repo.getDocument(it) })
        _ui.update { it.copy(importing = false) }
    }

    fun remove(id: Long) = _ui.update { s -> s.copy(inputs = s.inputs.filterNot { it.id == id }) }
    fun move(index: Int, delta: Int) = _ui.update { s ->
        val j = index + delta
        if (j !in s.inputs.indices) s else s.copy(inputs = s.inputs.toMutableList().apply { add(j, removeAt(index)) })
    }
    fun setOptions(o: ConvertOptions) = _ui.update { it.copy(options = o) }
    fun setName(n: String) = _ui.update { it.copy(outputName = n) }
    fun setTree(u: Uri?) = _ui.update { it.copy(treeUri = u) }

    fun start(): String? {
        val s = _ui.value
        if (s.inputs.isEmpty()) return null
        return jobs.start(
            ConvertRequest(
                type = type,
                inputs = s.inputs.map { ConvertInput(it.id, it.uri, it.name, it.format) },
                outputName = s.outputName.trim().ifEmpty { "VIGO" },
                options = s.options,
                targetTreeUri = s.treeUri?.toString(),
            ),
        )
    }
}

@HiltViewModel
class ConvertJobViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val jobs: ConvertJobs,
    private val repo: DocumentRepository,
) : ViewModel() {
    private val id = savedState.get<String>("job").orEmpty()
    val job: StateFlow<ConvertJob?> = jobs.jobs.map { it[id] }.stateIn(viewModelScope, SharingStarted.Eagerly, jobs.jobs.value[id])
    private val _outputs = MutableStateFlow<List<Document>>(emptyList())
    val outputs: StateFlow<List<Document>> = _outputs.asStateFlow()
    fun loadOutputs(ids: List<Long>) = viewModelScope.launch { _outputs.value = ids.mapNotNull { repo.getDocument(it) } }
    fun cancel() = jobs.cancel(id)
}
