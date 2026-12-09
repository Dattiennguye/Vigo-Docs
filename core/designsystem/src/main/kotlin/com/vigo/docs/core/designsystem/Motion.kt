package com.vigo.docs.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Hệ thống chuyển động của VIGO Docs.
 *
 * Nguyên tắc để mượt trên cả máy yếu:
 * - Chỉ animate thuộc tính lớp vẽ (scale, alpha, translation) qua graphicsLayer / drawWithContent,
 *   không animate kích thước hay bố cục → không tính lại layout mỗi khung hình.
 * - Hiệu ứng lặp (quét) chỉ vẽ lại, không recompose.
 * - [LocalReducedMotion] = true trên máy RAM thấp, khi người dùng tắt hoạt ảnh của Android,
 *   hoặc khi chọn "Giảm hiệu ứng" → bỏ hiệu ứng trang trí, giữ phản hồi cần thiết.
 */
object VigoMotion {
    const val SHORT = 160
    const val MEDIUM = 280
    const val LONG = 420
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
}

val LocalReducedMotion = staticCompositionLocalOf { false }

/** Thu nhỏ nhẹ khi nhấn, nảy lại khi thả. Chỉ đổi lớp vẽ, không đổi bố cục. */
@Composable
fun Modifier.pressScale(interactionSource: InteractionSource, pressedScale: Float = 0.95f): Modifier {
    if (LocalReducedMotion.current) return this
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "press",
    )
    return this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/**
 * Hiện dần + trượt lên, lần lượt theo [index]. Chỉ chạy khi [play] = true (VD: lần mở app đầu tiên),
 * để quay lại màn hình không phải xem lại hiệu ứng.
 */
@Composable
fun Modifier.staggeredEnter(index: Int, play: Boolean, distance: Dp = 18.dp): Modifier {
    if (!play || LocalReducedMotion.current) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(60L + index * 45L)
        progress.animateTo(1f, tween(VigoMotion.LONG, easing = VigoMotion.EmphasizedDecelerate))
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * distance.toPx()
    }
}

/** Hiện dần một lần khi nội dung vừa tải xong (VD: trang PDF vừa render). */
@Composable
fun Modifier.fadeInOnce(key: Any?, durationMs: Int = VigoMotion.MEDIUM): Modifier {
    if (LocalReducedMotion.current) return this
    val alpha = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { alpha.animateTo(1f, tween(durationMs)) }
    return this.graphicsLayer { this.alpha = alpha.value }
}

/**
 * Hiệu ứng quét: một vệt sáng chạy từ trên xuống kèm đuôi mờ — dùng khi đang phân tích tài liệu,
 * đang tải trang, và sau này cho máy quét / OCR.
 * Chỉ chạy trong pha vẽ (không recompose mỗi khung hình).
 */
@Composable
fun Modifier.scanEffect(
    active: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary,
    periodMs: Int = 1700,
): Modifier {
    if (!active) return this
    val reduced = LocalReducedMotion.current
    val transition = rememberInfiniteTransition(label = "scan")
    val p = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (reduced) periodMs * 2 else periodMs, easing = LinearEasing), RepeatMode.Restart),
        label = "scanProgress",
    )
    return this
        .clipToBounds()
        .drawWithContent {
            drawContent()
            // vào/ra mượt ở hai đầu
            val t = p.value
            val y = size.height * (t * 1.15f - 0.075f)
            val band = size.height * 0.22f
            val fade = when {
                t < 0.08f -> t / 0.08f
                t > 0.92f -> (1f - t) / 0.08f
                else -> 1f
            }.coerceIn(0f, 1f)
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to color.copy(alpha = 0.22f * fade),
                    startY = y - band,
                    endY = y,
                ),
                topLeft = Offset(0f, y - band),
                size = Size(size.width, band),
            )
            drawRect(
                color = color.copy(alpha = 0.25f * fade),
                topLeft = Offset(0f, y - 3.dp.toPx()),
                size = Size(size.width, 6.dp.toPx()),
            )
            drawLine(
                color = color.copy(alpha = fade),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
}

/** Bốn góc khung ngắm như máy quét. */
fun Modifier.scanFrame(color: Color, length: Dp = 18.dp, stroke: Dp = 3.dp, radius: Dp = 6.dp): Modifier =
    this.drawWithContent {
        drawContent()
        val l = length.toPx()
        val s = stroke.toPx()
        val r = radius.toPx()
        val w = size.width
        val h = size.height
        val st = Stroke(width = s, cap = StrokeCap.Round)
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(color, Offset(x, y + dy * r), Offset(x, y + dy * l), s, StrokeCap.Round)
            drawLine(color, Offset(x + dx * r, y), Offset(x + dx * l, y), s, StrokeCap.Round)
            drawArc(
                color = color,
                startAngle = when {
                    dx > 0 && dy > 0 -> 180f
                    dx < 0 && dy > 0 -> 270f
                    dx < 0 && dy < 0 -> 0f
                    else -> 90f
                },
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(if (dx > 0) x else x - 2 * r, if (dy > 0) y else y - 2 * r),
                size = Size(2 * r, 2 * r),
                style = st,
            )
        }
        corner(0f, 0f, 1f, 1f)
        corner(w, 0f, -1f, 1f)
        corner(0f, h, 1f, -1f)
        corner(w, h, -1f, -1f)
    }

/** Hình minh họa: trang giấy đang được quét. Dùng cho trạng thái chờ / phân tích. */
@Composable
fun ScanningPaper(modifier: Modifier = Modifier, width: Dp = 96.dp) {
    val primary = MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.outlineVariant
    Box(modifier.size(width + 24.dp, width * 1.3f + 24.dp).scanFrame(primary.copy(alpha = 0.9f)), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(width, width * 1.3f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White)
                .drawWithContent {
                    drawContent()
                    val pad = size.width * 0.16f
                    val gap = size.height * 0.11f
                    val widths = listOf(1f, 1f, 0.55f, 0f, 0.85f, 0.7f, 0.5f)
                    widths.forEachIndexed { i, f ->
                        if (f > 0f) {
                            drawRoundRect(
                                color = line,
                                topLeft = Offset(pad, pad + i * gap),
                                size = Size((size.width - 2 * pad) * f, gap * 0.42f),
                                cornerRadius = CornerRadius(gap),
                            )
                        }
                    }
                }
                .scanEffect(color = primary),
        )
    }
}

/** Lớp phủ "Đang phân tích tài liệu…" khi nhập tệp. */
@Composable
fun ProcessingOverlay(title: String, subtitle: String) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp,
            modifier = Modifier.padding(32.dp).width(280.dp).fadeInOnce(Unit, VigoMotion.SHORT),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                ScanningPaper(width = 84.dp)
                Spacer(Modifier.height(18.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
