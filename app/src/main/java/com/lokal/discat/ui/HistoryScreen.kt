package com.lokal.discat.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import com.lokal.discat.data.DistKind
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lokal.discat.data.History
import com.lokal.discat.data.Prefs
import com.lokal.discat.data.SizeFormat
import com.lokal.discat.i18n.t

/**
 * The history (the user's request, 2026-12-08): the main page's free space card of every past full scan, newest
 * on top, the time in place of "Свободное место" ("15 декабря, 15:34"). At most 100, once a minute (data/History.kt).
 */
@Composable
fun HistoryScreen() {
    val list = History.list
    Column(Modifier.fillMaxSize()) {
        TopBar(t("History"), subtitle = t("{n} record|{n} records", "n" to list.size))
        if (list.isEmpty()) Notice(Lucide.History, t("No records yet"), t("A record is added after every full scan, once a minute at most."))
        else LazyColumn(
            Modifier.fillMaxSize(),
            state = rememberLazyListState(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 6.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
        ) {
            items(list, key = { it.time }) { s ->
                StorageCard(SizeFormat.dateTime(s.time), s.storage) {
                    // The categories as they were then, big first (the user's request, 2026-12-08).
                    if (s.categories.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        // An own category keeps the colour the main page gives it (by its place in the settings).
                        val customs = Prefs.customs
                        var unknown = customs.size
                        s.categories.forEachIndexed { i, c ->
                            val b = c.builtin
                            val color = if (b != null) CatStyle.color(CatStyle.kind(b))
                            else CatStyle.color(DistKind.CUSTOM, customs.indexOfFirst { "c:" + it.id == c.key }.takeIf { it >= 0 } ?: unknown++)
                            if (i > 0) Hairline()
                            TileRow(if (b != null) t(c.name) else c.name, SizeFormat.size(c.bytes), dot = color)
                        }
                    }
                }
            }
        }
    }
}
