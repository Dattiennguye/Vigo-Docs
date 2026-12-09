package com.vigo.docs.core.designsystem

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.vigo.docs.domain.model.DocFormat
import com.vigo.docs.domain.model.Document
import com.vigo.docs.domain.model.PdfKind
import java.io.File

/** Bộ chọn tệp hệ thống (Storage Access Framework) — không cần quyền đọc bộ nhớ. */
@Composable
fun rememberDocumentPicker(onPicked: (List<Uri>) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) onPicked(uris)
    }
    return { launcher.launch(arrayOf("*/*")) }
}

@Composable
fun FormatBadge(format: DocFormat, modifier: Modifier = Modifier) {
    val c = format.category.color()
    Box(
        modifier
            .clip(RoundedCornerShape(5.dp))
            .background(c.copy(alpha = 0.12f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(format.label, color = c, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
    }
}

@Composable
fun DocumentThumb(doc: Document, size: Dp = 52.dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    val c = doc.format.category.color()
    Box(
        modifier
            .width(size)
            .height(size * 1.25f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        contentAlignment = Alignment.Center,
    ) {
        val thumb = doc.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
        if (thumb != null) {
            AsyncImage(model = thumb, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(doc.format.category.icon(), contentDescription = null, tint = c, modifier = Modifier.size(size * 0.45f))
        }
    }
}

@Composable
fun documentMeta(doc: Document): String {
    val parts = mutableListOf(doc.format.label)
    if (doc.format == DocFormat.PDF && doc.pageCount > 0) parts += stringResource(R.string.meta_pages, doc.pageCount)
    if (doc.fileSize > 0) parts += formatSize(doc.fileSize)
    parts += relativeTime(doc.lastOpenedAt)
    return parts.joinToString(" · ")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DocumentRow(
    doc: Document,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        tween(VigoMotion.SHORT),
        label = "rowBg",
    )
    val interaction = remember { MutableInteractionSource() }
    Surface(
        color = bg,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.98f)
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                DocumentThumb(doc, size = 44.dp)
                val checkScale by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.5f), label = "check")
                if (checkScale > 0.01f) {
                    Icon(
                        Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .graphicsLayer { scaleX = checkScale; scaleY = checkScale }
                            .size(18.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(doc.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (doc.isFavorite) Icon(Icons.Filled.Star, null, tint = VigoColors.Warning, modifier = Modifier.size(14.dp))
                    if (doc.pdfKind == PdfKind.SCANNED) ScanTag()
                    Text(
                        documentMeta(doc), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

@Composable
private fun ScanTag() {
    Box(
        Modifier.clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(stringResource(R.string.tag_scanned), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp)) }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun ComingSoonDialog(featureTitle: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(featureTitle) },
        text = { Text(stringResource(R.string.coming_soon_body)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
    )
}

@Composable
fun RenameDialog(currentName: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var value by remember { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_title)) },
        text = {
            Column {
                Text(stringResource(R.string.rename_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(value = value, onValueChange = { value = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = value.isNotBlank(), onClick = { onConfirm(value) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
fun DocumentInfoDialog(doc: Document, onDismiss: () -> Unit) {
    val kind = when (doc.pdfKind) {
        PdfKind.TEXT -> stringResource(R.string.pdf_kind_text)
        PdfKind.SCANNED -> stringResource(R.string.pdf_kind_scanned)
        PdfKind.MIXED -> stringResource(R.string.pdf_kind_mixed)
        PdfKind.ENCRYPTED -> stringResource(R.string.pdf_kind_encrypted)
        PdfKind.UNKNOWN -> null
    }
    val rows = buildList {
        add(stringResource(R.string.info_name) to doc.name)
        if (doc.originalName != doc.name) add(stringResource(R.string.info_original_name) to doc.originalName)
        add(stringResource(R.string.info_format) to doc.format.label)
        add(stringResource(R.string.info_size) to formatSize(doc.fileSize))
        if (doc.format == DocFormat.PDF && doc.pageCount > 0) add(stringResource(R.string.info_pages) to doc.pageCount.toString())
        if (doc.format == DocFormat.PDF && kind != null) add(stringResource(R.string.info_pdf_kind) to kind)
        add(
            stringResource(R.string.info_source) to stringResource(
                when (doc.source) {
                    com.vigo.docs.domain.model.DocSource.SHARED_COPY -> R.string.source_copy
                    com.vigo.docs.domain.model.DocSource.SCANNED -> R.string.source_scanned
                    com.vigo.docs.domain.model.DocSource.EXPORTED -> R.string.source_exported
                    com.vigo.docs.domain.model.DocSource.EDITED -> R.string.source_edited
                    com.vigo.docs.domain.model.DocSource.IMPORTED -> R.string.source_link
                },
            ),
        )
        add(stringResource(R.string.info_added) to dateTime(doc.createdAt))
        add(stringResource(R.string.info_opened) to dateTime(doc.lastOpenedAt))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.info_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { (k, v) ->
                    Column {
                        Text(k, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(v, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}
