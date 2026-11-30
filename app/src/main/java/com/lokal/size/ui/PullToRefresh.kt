package com.lokal.size.ui

import androidx.compose.animation.core.Animatable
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
import com.lokal.size.data.Store
import com.lokal.size.i18n.t
import kotlinx.coroutines.launch

/**
 * Pulling the page down past its top reads everything again — files, apps, free space (Video Player
 * ui/LibraryParts.kt PullToRescan); a bar fills up while pulling, so it shows how far is still to go.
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
                    scope.launch { pull.snapTo((pull.value + available.y * 0.5f).coerceAtMost(threshold * 1.3f)) }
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
        Box(Modifier.weight(1f).nestedScroll(connection)) { content() }
    }
}
