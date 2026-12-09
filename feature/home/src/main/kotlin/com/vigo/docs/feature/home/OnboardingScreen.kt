package com.vigo.docs.feature.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import com.vigo.docs.core.designsystem.ScanningPaper
import com.vigo.docs.core.designsystem.pressScale
import com.vigo.docs.core.designsystem.staggeredEnter
import kotlin.math.absoluteValue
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.vigo.docs.core.designsystem.R
import kotlinx.coroutines.launch

private data class Page(val icon: ImageVector, val title: Int, val body: Int)

@Composable
fun OnboardingScreen(onDone: () -> Unit, viewModel: HomeViewModel = hiltViewModel()) {
    val pages = listOf(
        Page(Icons.Outlined.FolderOpen, R.string.onb1_title, R.string.onb1_body),
        Page(Icons.Outlined.DocumentScanner, R.string.onb2_title, R.string.onb2_body),
        Page(Icons.Outlined.Shield, R.string.onb3_title, R.string.onb3_body),
    )
    val state = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val finish = { viewModel.finishOnboarding(); onDone() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding().padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = finish) { Text(stringResource(R.string.action_skip)) }
        }
        HorizontalPager(state, modifier = Modifier.weight(1f)) { i ->
            val p = pages[i]
            Column(
                Modifier.fillMaxSize().graphicsLayer {
                    // hiệu ứng chuyển trang: mờ dần + thu nhẹ theo vị trí kéo (chỉ lớp vẽ)
                    val offset = ((state.currentPage - i) + state.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                    alpha = 1f - offset * 0.7f
                    val s = 1f - offset * 0.12f
                    scaleX = s; scaleY = s
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                when (i) {
                    0 -> Image(painterResource(R.drawable.vigo_logo), null, Modifier.size(150.dp).staggeredEnter(0, true))
                    1 -> ScanningPaper(width = 104.dp)
                    else -> Box(
                        Modifier.size(140.dp).clip(RoundedCornerShape(40.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) { Icon(p.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp)) }
                }
                Spacer(Modifier.height(36.dp))
                Text(stringResource(p.title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(p.body), style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.Center) {
            repeat(pages.size) { i ->
                val active = state.currentPage == i
                val w by animateDpAsState(if (active) 22.dp else 8.dp, spring(dampingRatio = 0.7f), label = "dot")
                Box(
                    Modifier.padding(4.dp).height(8.dp).width(w).clip(CircleShape)
                        .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                )
            }
        }
        val interaction = remember { MutableInteractionSource() }
        Button(
            interactionSource = interaction,
            onClick = {
                if (state.currentPage < pages.lastIndex) scope.launch { state.animateScrollToPage(state.currentPage + 1) } else finish()
            },
            modifier = Modifier.fillMaxWidth().height(52.dp).pressScale(interaction),
        ) {
            Text(stringResource(if (state.currentPage < pages.lastIndex) R.string.action_next else R.string.action_start))
        }
    }
}
