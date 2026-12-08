package com.lokal.discat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokal.discat.data.DupGroup
import com.lokal.discat.data.DupLevel
import com.lokal.discat.data.FileEntry
import com.lokal.discat.data.SizeFormat
import com.lokal.discat.data.Store
import com.lokal.discat.i18n.t
import kotlinx.coroutines.launch

/**
 * All duplicates (the user's request, 2026-12-08), by levels of similarity: identical files (100 %), then almost
 * identical, very similar and similar photos. Every group is a card, the copy to keep first ("Оставить").
 * As the file lists: tap — open, long press — select; "Выбрать лишние" ticks all but the kept copy of every group.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DuplicatesScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val report = Store.visibleDuplicates
    val groups = report?.groups.orEmpty()
    var selecting by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val present = groups.flatMap { g -> g.files }.associateBy { it.path }

    fun clearSelection() {
        selected = emptySet()
        selecting = false
    }
    LaunchedEffect(report) { selected = selected.filterTo(HashSet()) { it in present } }
    BackHandler(enabled = selecting) { clearSelection() }

    fun toggle(f: FileEntry) {
        selected = if (f.path in selected) selected - f.path else selected + f.path
    }

    val chosen = selected.mapNotNull { present[it] }
    val progress = dupProgressText()
    Column(Modifier.fillMaxSize()) {
        if (selecting) {
            TopBar(
                t("Selected: {n}", "n" to chosen.size),
                subtitle = SizeFormat.size(chosen.sumOf { it.size }),
                left = { TextBtn(t("Deselect all")) { clearSelection() } },
            ) {
                IconBtn(Lucide.Trash2, { if (chosen.isNotEmpty()) confirm = true }, tint = Lk.red, enabled = chosen.isNotEmpty())
            }
        } else {
            TopBar(
                t("Duplicates"),
                subtitle = progress ?: report?.let { "${groupsText(it.groups.size)} · ${SizeFormat.size(it.extra)}" },
            ) {
                if (groups.isNotEmpty()) TextBtn(t("Select extra")) {
                    selected = report!!.extras().mapTo(HashSet()) { it.path }
                    selecting = true
                }
            }
        }
        when {
            report == null -> EmptyText(progress ?: t("Counting…"))
            groups.isEmpty() -> Notice(Lucide.Copy, t("No duplicates"), progress)
            else -> PullToRefresh {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = rememberLazyListState(),
                    contentPadding = PaddingValues(bottom = 8.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
                ) {
                    item(key = "hint") {
                        Hint(t("Identical files match byte for byte. Photos are compared by look: re-saved, resized and burst shots. “Select extra” ticks all but one copy of every group: the oldest of identical files, the biggest of similar photos."))
                    }
                    report.levels.forEach { (level, list) ->
                        item(key = "level-${level.name}") { SectionLabel(levelTitle(level), Modifier.padding(top = 8.dp)) }
                        items(list, key = { g -> "${level.name}:${g.keep.path}" }) { g ->
                            GroupCard(g, selecting, selected, onClick = { f -> if (selecting) toggle(f) else SystemActions.openFile(context, f) }) { f ->
                                selecting = true
                                selected = selected + f.path
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirm) {
        val close = { confirm = false }
        val wholeGroups = groups.count { g -> g.files.all { it.path in selected } }
        ConfirmDialog(t("Delete {files}?", "files" to filesText(chosen.size)), close) {
            chosen.take(3).forEach { Text(it.name, style = Lk.sansStyle(14.sp, color = Lk.text), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            if (chosen.size > 3) Text(t("and {files} more", "files" to filesText(chosen.size - 3)), style = Lk.sansStyle(14.sp, color = Lk.muted))
            if (wholeGroups > 0) Text(
                t("Groups with every copy selected: {n}. Nothing of them will be left.", "n" to wholeGroups),
                style = Lk.sansStyle(13.sp, color = Lk.red), modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                t("{size} will be deleted from the phone for good.", "size" to SizeFormat.size(chosen.sumOf { it.size })),
                style = Lk.sansStyle(13.sp, color = Lk.muted), modifier = Modifier.padding(top = 8.dp),
            )
            DialogButtons(t("Delete"), close) {
                close()
                val list = chosen
                scope.launch {
                    val failed = Store.delete(list)
                    clearSelection()
                    toast(if (failed == 0) t("Deleted: {files}", "files" to filesText(list.size)) else t("Could not delete: {files}", "files" to filesText(failed)))
                }
            }
        }
    }
}

/** "100 % · Одинаковые файлы", "95–99 % · Почти одинаковые фото". */
private fun levelTitle(l: DupLevel): String =
    (if (l.min == l.max) "${l.min} %" else "${l.min}–${l.max} %") + " · " + t(l.title)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupCard(g: DupGroup, selecting: Boolean, selected: Set<String>, onClick: (FileEntry) -> Unit, onLongClick: (FileEntry) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp)).background(Lk.elevated).border(1.dp, Lk.border, RoundedCornerShape(12.dp))
            .padding(vertical = 6.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge(similarityText(g.similarity), if (g.exact) Lk.accent else Lk.muted)
            Spacer(Modifier.width(8.dp))
            Text(filesText(g.files.size), style = Lk.sansStyle(13.sp, color = Lk.muted), modifier = Modifier.weight(1f))
            Text(t("extra {size}", "size" to SizeFormat.size(g.extra)), style = Lk.monoStyle(12.sp, Lk.text))
        }
        g.sorted.forEach { f ->
            Row(
                Modifier.fillMaxWidth().combinedClickable(onClick = { onClick(f) }, onLongClick = { onLongClick(f) })
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selecting) {
                    SelectCircle(f.path in selected)
                    Spacer(Modifier.width(10.dp))
                }
                FileThumb(f, 44.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(f.name, style = Lk.sansStyle(14.sp, FontWeight.Medium, Lk.white), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(f.shownFolder.removePrefix("/storage/emulated/0").ifEmpty { "/" }, style = Lk.monoStyle(11.sp, Lk.muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (f === g.keep) Row(Modifier.padding(top = 3.dp)) { Badge(t("Keep"), Lk.green) }
                }
                Spacer(Modifier.width(8.dp))
                Text(SizeFormat.size(f.size), style = Lk.monoStyle(12.sp, Lk.text))
            }
        }
    }
}
