package com.vigo.docs

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vigo.docs.domain.model.AppSettings
import com.vigo.docs.domain.repository.DocumentRepository
import com.vigo.docs.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

sealed interface OpenRequest {
    data class Document(val id: Long) : OpenRequest
    data object Library : OpenRequest
    data object Failed : OpenRequest
}

@HiltViewModel
class MainViewModel @Inject constructor(
    private val documents: DocumentRepository,
    settings: SettingsRepository,
) : ViewModel() {

    val settings: StateFlow<AppSettings?> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    private val _open = Channel<OpenRequest>(Channel.BUFFERED)
    val openRequests = _open.receiveAsFlow()

    init {
        // Thùng rác: tự xóa khỏi thư viện sau 30 ngày (không xóa tệp gốc).
        viewModelScope.launch { runCatching { documents.purgeTrash(TimeUnit.DAYS.toMillis(30)) } }
    }

    /** Tệp mở từ ứng dụng khác ("Mở bằng" / "Chia sẻ"). */
    fun importExternal(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _importing.value = true
            val r = try {
                documents.importUris(uris.map { it.toString() })
            } finally {
                _importing.value = false
            }
            _open.send(
                when {
                    r.documentIds.size == 1 -> OpenRequest.Document(r.documentIds.first())
                    r.documentIds.size > 1 -> OpenRequest.Library
                    else -> OpenRequest.Failed
                },
            )
        }
    }
}
