package com.vigo.docs.feature.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vigo.docs.domain.model.Document
import com.vigo.docs.domain.repository.DocumentRepository
import com.vigo.docs.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface HomeEvent {
    data class Open(val id: Long) : HomeEvent
    data object ShowLibrary : HomeEvent
    data class ImportFailed(val count: Int) : HomeEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val documents: DocumentRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    val recent: StateFlow<List<Document>?> = documents.observeRecent(10)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun import(uris: List<Uri>) {
        viewModelScope.launch {
            _importing.value = true
            val result = documents.importUris(uris.map { it.toString() })
            _importing.value = false
            when {
                result.documentIds.size == 1 -> _events.send(HomeEvent.Open(result.documentIds.first()))
                result.documentIds.size > 1 -> _events.send(HomeEvent.ShowLibrary)
            }
            if (result.failures > 0) _events.send(HomeEvent.ImportFailed(result.failures))
        }
    }

    fun finishOnboarding() {
        viewModelScope.launch { settings.setOnboardingDone(true) }
    }
}
