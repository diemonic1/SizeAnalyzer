package com.lokal.discat.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokal.discat.data.Store
import com.lokal.discat.i18n.t
import kotlinx.coroutines.launch

/**
 * Pulling the page down past its top reads everything again — files, apps, free space (Video Player
 * ui/LibraryParts.kt PullToRescan); a bar fills up while pulling, so it shows how far is still to go.
 * The bar follows the finger one to one (it was half the move: too long a pull, 2026-12-08).
 * Nothing happens while a scan is running.
 */
@Composable
fun PullToRefresh(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val threshold = with(density) { 120.dp.toPx() }
    val pull = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val busy by rememberUpdatedState(Store.scanning)
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pull.value > 0f && available.y < 0f) {
                    val used = maxOf(available.y, -pull.value)
                    scope.launch { pull.snapTo(pull.value + used) }
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && !busy) {
                    scope.launch { pull.snapTo((pull.value + available.y).coerceAtMost(threshold * 1.3f)) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pull.value <= 0f) return Velocity.Zero
                if (pull.value >= threshold) Store.refreshAll()
                pull.animateTo(0f)
                return available
            }
        }
    }
    val accent = Lk.accent
    Column(modifier.fillMaxSize()) {
        if (pull.value > 0f) {
            val f = (pull.value / threshold).coerceIn(0f, 1f)
            Column(
                Modifier.fillMaxWidth().height(with(density) { pull.value.toDp() }).background(Lk.elevated),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    (if (f >= 1f) t("Release to refresh") else t("Pull to refresh")).uppercase(),
                    style = Lk.label(10.sp, if (f >= 1f) accent else Lk.muted), maxLines = 1,
                )
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth(0.6f).height(3.dp).clip(CircleShape).background(Lk.border)) {
                    Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(accent))
                }
            }
        }
        if (busy && pull.value <= 0f) ScanStrip()
        Box(Modifier.weight(1f).nestedScroll(connection)) { content() }
    }
}

/**
 * While the files are read: a small line with how many are found and a thin bar with a moving piece
 * (the user's request, 2026-12-08: a pull inside a list showed no progress).
 */
@Composable
fun ScanStrip() {
    val accent = Lk.accent
    val move = rememberInfiniteTransition(label = "scan")
    val x by move.animateFloat(0f, 1f, infiniteRepeatable(tween(1_100, easing = LinearEasing)), label = "x")
    Column(Modifier.fillMaxWidth().background(Lk.elevated)) {
        Text(
            t("Scanning… {files}", "files" to filesText(Store.scannedCount)).uppercase(),
            style = Lk.label(10.sp, Lk.muted), maxLines = 1,
            modifier = Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 4.dp), textAlign = TextAlign.Center,
        )
        Box(
            Modifier.fillMaxWidth().height(2.dp).background(Lk.border).drawBehind {
                val piece = size.width * 0.3f
                val left = -piece + (size.width + piece) * x
                drawRect(accent, Offset(left, 0f), Size(piece, size.height))
            },
        )
    }
}
