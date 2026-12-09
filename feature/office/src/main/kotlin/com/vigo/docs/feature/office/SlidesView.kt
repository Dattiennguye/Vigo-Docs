package com.vigo.docs.feature.office

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.vigo.docs.domain.office.Presentation
import com.vigo.docs.domain.office.Slide
import com.vigo.docs.domain.office.SlideItem
import kotlinx.coroutines.launch
import java.io.File

/** Vẽ một slide theo đúng vị trí các khung chữ / ảnh trong tệp PPTX. */
@Composable
internal fun SlideCanvas(slide: Slide, aspect: Float, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.aspectRatio(1f / aspect).background(Color.White)) {
        val w = maxWidth
        val h = maxHeight
        val scale = with(LocalDensity.current) { w.toPx() / 960f } // 960 px ~ 10 inch ở 96 dpi
        for (item in slide.items) {
            val m = Modifier.offset(w * item.x, h * item.y).size(w * item.w, h * item.h)
            when (item) {
                is SlideItem.Picture -> AsyncImage(File(item.path), null, contentScale = ContentScale.Fit, modifier = m)
                is SlideItem.TextBox -> Column(m) {
                    for (p in item.paragraphs) {
                        val pt = p.runs.firstNotNullOfOrNull { it.sizePt } ?: if (item.isTitle) 32f else 18f
                        Text(
                            buildAnnotatedString { append(annotated(p.copy(runs = p.runs.map { it.copy(sizePt = null) }))) },
                            fontSize = with(LocalDensity.current) { (pt * 1.333f * scale).toSp() },
                            fontWeight = if (item.isTitle) FontWeight.Bold else null,
                            textAlign = p.align.toCompose(),
                            color = Color(0xFF1B1B1F),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SlidesView(p: Presentation) {
    val pager = rememberPagerState { p.slides.size.coerceAtLeast(1) }
    val scope = rememberCoroutineScope()
    val thumbs = rememberLazyListState()
    LaunchedEffect(pager.currentPage) { thumbs.animateScrollToItem(pager.currentPage) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        if (p.slides.isEmpty()) { Text("—", Modifier.padding(24.dp)); return }
        HorizontalPager(pager, Modifier.weight(1f), contentPadding = PaddingValues(16.dp), pageSpacing = 16.dp) { i ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                SlideCanvas(p.slides[i], p.aspect, Modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(6.dp)))
            }
        }
        Text("${pager.currentPage + 1} / ${p.slides.size}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.CenterHorizontally))
        LazyRow(state = thumbs, contentPadding = PaddingValues(12.dp)) {
            items(p.slides.size) { i ->
                SlideCanvas(
                    p.slides[i], p.aspect,
                    Modifier.width(96.dp).padding(end = 8.dp)
                        .border(if (i == pager.currentPage) 2.dp else 0.5.dp, if (i == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                        .clickable { scope.launch { pager.animateScrollToPage(i) } },
                )
            }
        }
    }
}

/** Trình chiếu toàn màn hình: chạm nửa phải → slide sau, nửa trái → slide trước. */
@Composable
internal fun Slideshow(p: Presentation, onExit: () -> Unit) {
    val pager = rememberPagerState { p.slides.size.coerceAtLeast(1) }
    val scope = rememberCoroutineScope()
    BackHandler { onExit() }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { i ->
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures { o ->
                        scope.launch {
                            if (o.x > size.width / 2) { if (pager.currentPage < p.slides.lastIndex) pager.animateScrollToPage(pager.currentPage + 1) else onExit() }
                            else if (pager.currentPage > 0) pager.animateScrollToPage(pager.currentPage - 1)
                        }
                    }
                },
                contentAlignment = Alignment.Center,
            ) {
                p.slides.getOrNull(i)?.let { SlideCanvas(it, p.aspect, Modifier.fillMaxWidth()) }
            }
        }
        Text("${pager.currentPage + 1}/${p.slides.size}", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp))
    }
}

