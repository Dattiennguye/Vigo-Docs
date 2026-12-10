package com.vigo.docs.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.TextDecrease
import androidx.compose.material.icons.outlined.TextIncrease
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vigo.docs.domain.model.TextFont

/** Căn lề dùng chung cho thanh định dạng. */
enum class AlignChoice { LEFT, CENTER, RIGHT, JUSTIFY }

fun TextFont.composeFamily(): FontFamily = when (this) {
    TextFont.SANS -> FontFamily.SansSerif
    TextFont.SERIF -> FontFamily.Serif
    TextFont.MONO -> FontFamily.Monospace
}

fun AlignChoice.toTextAlign(): TextAlign = when (this) {
    AlignChoice.LEFT -> TextAlign.Start
    AlignChoice.CENTER -> TextAlign.Center
    AlignChoice.RIGHT -> TextAlign.End
    AlignChoice.JUSTIFY -> TextAlign.Justify
}

@Composable
fun TextFont.label(): String = stringResource(
    when (this) {
        TextFont.SANS -> R.string.font_sans
        TextFont.SERIF -> R.string.font_serif
        TextFont.MONO -> R.string.font_mono
    },
)

/**
 * Thanh định dạng chữ dùng chung: kiểu chữ · cỡ chữ (nhỏ/to) · căn lề (trái/giữa/phải/đều) · đậm · nghiêng.
 * Phần nào truyền null thì không hiển thị.
 */
@Composable
fun TextFormatBar(
    font: TextFont?,
    onFont: ((TextFont) -> Unit)?,
    sizeLabel: String?,
    onSmaller: (() -> Unit)?,
    onLarger: (() -> Unit)?,
    align: AlignChoice?,
    onAlign: ((AlignChoice) -> Unit)?,
    bold: Boolean?,
    onBold: (() -> Unit)?,
    italic: Boolean?,
    onItalic: (() -> Unit)?,
    modifier: Modifier = Modifier,
    showJustify: Boolean = true,
) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = modifier) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (font != null && onFont != null) {
                var open by remember { mutableStateOf(false) }
                Box {
                    Row(
                        Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(10.dp)).clickable { open = true }.padding(start = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(font.label(), fontFamily = font.composeFamily(), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        Icon(Icons.Outlined.ArrowDropDown, stringResource(R.string.fmt_font))
                    }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        TextFont.entries.forEach { f ->
                            DropdownMenuItem(
                                text = { Text(f.label() + " — Chữ Việt Aa", fontFamily = f.composeFamily()) },
                                onClick = { open = false; onFont(f) },
                                trailingIcon = if (f == font) ({ Text("✓", color = MaterialTheme.colorScheme.primary) }) else null,
                            )
                        }
                    }
                }
                Sep()
            }
            if (onSmaller != null && onLarger != null) {
                ToolIcon(Icons.Outlined.TextDecrease, stringResource(R.string.fmt_smaller), false, onSmaller)
                if (sizeLabel != null) Text(sizeLabel, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 44.dp))
                ToolIcon(Icons.Outlined.TextIncrease, stringResource(R.string.fmt_larger), false, onLarger)
                Sep()
            }
            if (align != null && onAlign != null) {
                ToolIcon(Icons.AutoMirrored.Outlined.FormatAlignLeft, stringResource(R.string.fmt_align_left), align == AlignChoice.LEFT) { onAlign(AlignChoice.LEFT) }
                ToolIcon(Icons.Outlined.FormatAlignCenter, stringResource(R.string.fmt_align_center), align == AlignChoice.CENTER) { onAlign(AlignChoice.CENTER) }
                ToolIcon(Icons.AutoMirrored.Outlined.FormatAlignRight, stringResource(R.string.fmt_align_right), align == AlignChoice.RIGHT) { onAlign(AlignChoice.RIGHT) }
                if (showJustify) ToolIcon(Icons.Outlined.FormatAlignJustify, stringResource(R.string.fmt_align_justify), align == AlignChoice.JUSTIFY) { onAlign(AlignChoice.JUSTIFY) }
                Sep()
            }
            if (bold != null && onBold != null) ToolIcon(Icons.Outlined.FormatBold, stringResource(R.string.fmt_bold), bold, onBold)
            if (italic != null && onItalic != null) ToolIcon(Icons.Outlined.FormatItalic, stringResource(R.string.fmt_italic), italic, onItalic)
        }
    }
}

@Composable
private fun Sep() {
    Spacer(Modifier.width(2.dp))
    VerticalDivider(Modifier.height(24.dp), color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(Modifier.width(2.dp))
}

@Composable
private fun ToolIcon(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
