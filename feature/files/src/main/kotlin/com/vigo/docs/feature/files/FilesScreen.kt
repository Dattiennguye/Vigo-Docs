package com.vigo.docs.feature.files

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.unit.IntOffset
import com.vigo.docs.core.designsystem.LocalReducedMotion
import com.vigo.docs.core.designsystem.ProcessingOverlay
import com.vigo.docs.core.designsystem.VigoMotion
import com.vigo.docs.core.designsystem.pressScale
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vigo.docs.core.common.ExternalActions
import com.vigo.docs.core.designsystem.DocumentInfoDialog
import com.vigo.docs.core.designsystem.DocumentRow
import com.vigo.docs.core.designsystem.EmptyState
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.core.designsystem.RenameDialog
import com.vigo.docs.core.designsystem.rememberDocumentPicker
import com.vigo.docs.domain.model.Document
import com.vigo.docs.domain.model.LibraryFilter
import com.vigo.docs.domain.model.SortOrder

private fun LibraryFilter.label() = when (this) {
    LibraryFilter.RECENT -> R.string.filter_recent
    LibraryFilter.ALL -> R.string.filter_all
    LibraryFilter.PDF -> R.string.filter_pdf
    LibraryFilter.DOCUMENT -> R.string.filter_document
    LibraryFilter.SHEET -> R.string.filter_sheet
    LibraryFilter.SLIDE -> R.string.filter_slide
    LibraryFilter.IMAGE -> R.string.filter_image
    LibraryFilter.SCANNED -> R.string.filter_scanned
    LibraryFilter.EXPORTED -> R.string.filter_exported
    LibraryFilter.EDITED -> R.string.filter_edited
    LibraryFilter.FAVORITE -> R.string.filter_favorite
    LibraryFilter.TRASH -> R.string.filter_trash
}

private fun SortOrder.label() = when (this) {
    SortOrder.RECENT_OPENED -> R.string.sort_recent
    SortOrder.NAME -> R.string.sort_name
    SortOrder.DATE_ADDED -> R.string.sort_date
    SortOrder.SIZE -> R.string.sort_size
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    focusSearch: Boolean,
    onOpenDocument: (Long) -> Unit,
    viewModel: FilesViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val docs by viewModel.documents.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val pick = rememberDocumentPicker { viewModel.import(it) }
    val focus = remember { FocusRequester() }

    var renameTarget by remember { mutableStateOf<Document?>(null) }
    var infoTarget by remember { mutableStateOf<Document?>(null) }
    var confirmRemove by remember { mutableStateOf<Set<Long>?>(null) }
    var sortMenu by remember { mutableStateOf(false) }
    var openWithFailed by rememberSaveable { mutableStateOf(false) }

    val inTrash = query.filter == LibraryFilter.TRASH
    val reduced = LocalReducedMotion.current
    val selecting = selection.isNotEmpty()
    BackHandler(enabled = selecting) { viewModel.clearSelection() }

    LaunchedEffect(focusSearch) { if (focusSearch) runCatching { focus.requestFocus() } }
    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            when (e) {
                is FilesEvent.Open -> onOpenDocument(e.id)
                is FilesEvent.Imported -> snackbar.showSnackbar(context.getString(R.string.imported_n, e.count))
                is FilesEvent.ImportFailed -> snackbar.showSnackbar(context.getString(R.string.import_failed, e.count))
            }
        }
    }
    LaunchedEffect(openWithFailed) {
        if (openWithFailed) { snackbar.showSnackbar(context.getString(R.string.no_app_to_open)); openWithFailed = false }
    }

    fun selectedDocs() = docs.orEmpty().filter { it.id in selection }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
          AnimatedContent(
            targetState = selecting,
            transitionSpec = { fadeIn(tween(VigoMotion.SHORT)) togetherWith fadeOut(tween(120)) },
            label = "topBar",
          ) { selectingBar ->
            if (selectingBar) {
                TopAppBar(
                    title = { Text(stringResource(R.string.selected_n, selection.size)) },
                    navigationIcon = { IconButton(onClick = viewModel::clearSelection) { Icon(Icons.Outlined.Close, stringResource(R.string.action_close)) } },
                    actions = {
                        IconButton(onClick = viewModel::selectAll) { Icon(Icons.Outlined.SelectAll, stringResource(R.string.action_select_all)) }
                        if (inTrash) {
                            IconButton(onClick = { viewModel.restore(selection) }) { Icon(Icons.Outlined.Restore, stringResource(R.string.action_restore)) }
                            IconButton(onClick = { confirmRemove = selection }) { Icon(Icons.Outlined.DeleteForever, stringResource(R.string.action_remove_forever)) }
                        } else {
                            val allFav = selectedDocs().all { it.isFavorite }
                            IconButton(onClick = { viewModel.setFavorite(selection, !allFav) }) {
                                Icon(if (allFav) Icons.Outlined.Star else Icons.Outlined.StarOutline, stringResource(R.string.action_favorite))
                            }
                            val pdfs = selectedDocs().filter { it.format == com.vigo.docs.domain.model.DocFormat.PDF }
                            if (pdfs.size >= 2 && pdfs.size == selection.size) {
                                IconButton(onClick = { viewModel.mergePdfs(pdfs.map { it.id }, context.getString(R.string.merge_default_name, pdfs.size)) }) {
                                    Icon(Icons.Outlined.MergeType, stringResource(R.string.cv_merge))
                                }
                            }
                            IconButton(onClick = { ExternalActions.share(context, selectedDocs().map { it.uri to it.mimeType }) }) {
                                Icon(Icons.Outlined.Share, stringResource(R.string.action_share))
                            }
                            IconButton(onClick = { viewModel.trash(selection) }) { Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.action_trash)) }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                )
            } else {
                TopAppBar(
                    title = { Text(stringResource(R.string.nav_files)) },
                    actions = {
                        Box {
                            IconButton(onClick = { sortMenu = true }) { Icon(Icons.Outlined.Sort, stringResource(R.string.sort_title)) }
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                SortOrder.entries.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(s.label()) + if (s == query.sort) "  ✓" else "") },
                                        onClick = { viewModel.setSort(s); sortMenu = false },
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            }
          }
        },
        floatingActionButton = {
            AnimatedVisibility(
                // Danh sách trống đã có nút "Mở tệp" ở giữa → ẩn nút nổi để không trùng
                visible = !selecting && !inTrash && docs?.isEmpty() != true,
                enter = scaleIn(spring(dampingRatio = 0.6f)) + fadeIn(),
                exit = scaleOut() + fadeOut(),
            ) {
                val fabInteraction = remember { MutableInteractionSource() }
                ExtendedFloatingActionButton(
                    interactionSource = fabInteraction,
                    modifier = Modifier.pressScale(fabInteraction),
                    onClick = pick,
                    icon = { Icon(Icons.Outlined.Add, null) },
                    text = { Text(stringResource(R.string.tool_open)) },
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query.search,
                onValueChange = viewModel::setSearch,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = {
                    if (query.search.isNotEmpty()) IconButton(onClick = { viewModel.setSearch("") }) { Icon(Icons.Outlined.Close, stringResource(R.string.action_clear)) }
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).focusRequester(focus),
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                items(LibraryFilter.entries) { f ->
                    FilterChip(
                        selected = query.filter == f,
                        onClick = { viewModel.setFilter(f) },
                        label = { Text(stringResource(f.label())) },
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }
            if (inTrash) {
                Text(
                    stringResource(R.string.trash_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)).padding(10.dp),
                )
            }
            val list = docs
            when {
                list == null -> Unit
                list.isEmpty() -> EmptyState(
                    icon = Icons.Outlined.FolderOpen,
                    title = stringResource(if (query.search.isNotBlank()) R.string.empty_search_title else R.string.empty_library_title),
                    message = stringResource(if (query.search.isNotBlank()) R.string.empty_search_body else R.string.empty_library_body),
                    actionLabel = if (inTrash || query.search.isNotBlank()) null else stringResource(R.string.tool_open),
                    onAction = pick,
                )
                else -> LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp)) {
                    items(list, key = { it.id }) { doc ->
                        DocumentRow(
                            doc = doc,
                            selected = doc.id in selection,
                            onClick = { if (selecting) viewModel.toggleSelect(doc.id) else if (!inTrash) onOpenDocument(doc.id) else viewModel.toggleSelect(doc.id) },
                            onLongClick = { viewModel.toggleSelect(doc.id) },
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = if (reduced) null else tween(VigoMotion.MEDIUM),
                                    placementSpec = if (reduced) null else spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold),
                                    fadeOutSpec = if (reduced) null else tween(VigoMotion.SHORT),
                                )
                                .padding(vertical = 3.dp),
                            trailing = if (selecting) null else {
                                {
                                    ItemMenu(
                                        doc = doc,
                                        inTrash = inTrash,
                                        onOpenWith = { if (!ExternalActions.openWith(context, doc.uri, doc.mimeType)) openWithFailed = true },
                                        onShare = { ExternalActions.share(context, listOf(doc.uri to doc.mimeType)) },
                                        onRename = { renameTarget = doc },
                                        onFavorite = { viewModel.setFavorite(listOf(doc.id), !doc.isFavorite) },
                                        onInfo = { infoTarget = doc },
                                        onTrash = { viewModel.trash(listOf(doc.id)) },
                                        onRestore = { viewModel.restore(listOf(doc.id)) },
                                        onRemove = { confirmRemove = setOf(doc.id) },
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    AnimatedVisibility(importing, enter = fadeIn(), exit = fadeOut()) {
        ProcessingOverlay(stringResource(R.string.processing_title), stringResource(R.string.processing_body))
    }

    renameTarget?.let { d -> RenameDialog(d.name, onDismiss = { renameTarget = null }) { viewModel.rename(d.id, it); renameTarget = null } }
    infoTarget?.let { d -> DocumentInfoDialog(d) { infoTarget = null } }
    confirmRemove?.let { ids ->
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text(stringResource(R.string.remove_title)) },
            text = { Text(stringResource(R.string.remove_body)) },
            confirmButton = { TextButton(onClick = { viewModel.removeForever(ids); confirmRemove = null }) { Text(stringResource(R.string.action_remove_forever)) } },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun ItemMenu(
    doc: Document,
    inTrash: Boolean,
    onOpenWith: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onFavorite: () -> Unit,
    onInfo: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onRemove: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.action_more)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            @Composable
            fun item(icon: ImageVector, label: Int, action: () -> Unit) = DropdownMenuItem(
                leadingIcon = { Icon(icon, null) },
                text = { Text(stringResource(label)) },
                onClick = { open = false; action() },
            )
            if (inTrash) {
                item(Icons.Outlined.Restore, R.string.action_restore, onRestore)
                item(Icons.Outlined.DeleteForever, R.string.action_remove_forever, onRemove)
            } else {
                item(Icons.Outlined.OpenInNew, R.string.action_open_with, onOpenWith)
                item(Icons.Outlined.Share, R.string.action_share, onShare)
                item(Icons.Outlined.DriveFileRenameOutline, R.string.action_rename, onRename)
                item(if (doc.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline, if (doc.isFavorite) R.string.action_unfavorite else R.string.action_favorite, onFavorite)
                item(Icons.Outlined.Info, R.string.action_info, onInfo)
                item(Icons.Outlined.DeleteOutline, R.string.action_trash, onTrash)
            }
        }
    }
}

