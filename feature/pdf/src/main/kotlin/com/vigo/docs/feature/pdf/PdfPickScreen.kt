package com.vigo.docs.feature.pdf

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vigo.docs.core.designsystem.DocumentRow
import com.vigo.docs.core.designsystem.EmptyState
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.domain.model.DocFormat
import com.vigo.docs.domain.model.Document
import com.vigo.docs.domain.model.LibraryFilter
import com.vigo.docs.domain.model.LibraryQuery
import com.vigo.docs.domain.repository.DocumentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PdfPickViewModel @Inject constructor(private val repo: DocumentRepository) : ViewModel() {
    val pdfs: StateFlow<List<Document>?> = repo.observeLibrary(LibraryQuery(LibraryFilter.PDF))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    fun import(uri: Uri, onDone: (Long) -> Unit) = viewModelScope.launch {
        _importing.value = true
        val r = repo.importUris(listOf(uri.toString()))
        _importing.value = false
        r.documentIds.firstOrNull()?.let { id -> if (repo.getDocument(id)?.format == DocFormat.PDF) onDone(id) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfPickScreen(onBack: () -> Unit, onPicked: (Long) -> Unit, viewModel: PdfPickViewModel = hiltViewModel()) {
    val pdfs by viewModel.pdfs.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) viewModel.import(uri, onPicked) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.pdf_pick_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(12.dp)) {
            item {
                if (importing) LinearProgressIndicator(Modifier.fillMaxWidth())
                OutlinedButton(onClick = { pick.launch(arrayOf("application/pdf")) }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Icon(Icons.Outlined.FolderOpen, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.pdf_pick_device))
                }
            }
            val list = pdfs
            if (list != null && list.isEmpty()) item { EmptyState(Icons.Outlined.PictureAsPdf, stringResource(R.string.pdf_pick_empty), stringResource(R.string.pdf_pick_empty_body)) }
            items(list.orEmpty(), key = { it.id }) { d -> DocumentRow(d, onClick = { onPicked(d.id) }, modifier = Modifier.padding(vertical = 3.dp)) }
        }
    }
}

