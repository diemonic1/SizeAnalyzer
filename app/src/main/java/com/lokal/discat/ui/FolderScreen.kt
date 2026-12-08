package com.lokal.discat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokal.discat.data.FolderItem
import com.lokal.discat.data.Folders
import com.lokal.discat.data.SizeFormat
import com.lokal.discat.data.Store
import com.lokal.discat.i18n.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A folder (an own category by folder, then any subfolder, the user's request, 2026-12-08): the subfolders with
 * everything inside them and the files right here, sorted together by size. Tap a folder — open it; tap a file —
 * open it in its app; long press a file — select files and delete them, as in the file lists.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderScreen(path: String, title: String?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val files = Store.files
    val items by produceState<List<FolderItem>?>(null, files, path) {
        value = files?.let { withContext(Dispatchers.Default) { Folders.children(it, path) } }
    }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val fileItems = items.orEmpty().filterIsInstance<FolderItem.File>().map { it.entry }
    val byPath = fileItems.associateBy { it.path }

    fun clearSelection() {
        selected = emptySet()
        selecting = false
    }
    LaunchedEffect(items) { if (items != null) selected = selected.filterTo(HashSet()) { it in byPath } }
    BackHandler(enabled = selecting) { clearSelection() }

    val chosen = selected.mapNotNull { byPath[it] }
    val shortPath = path.removePrefix("/storage/emulated/0").ifEmpty { "/" }
    Column(Modifier.fillMaxSize()) {
        if (selecting) {
            TopBar(
                t("Selected: {n}", "n" to chosen.size),
                subtitle = SizeFormat.size(chosen.sumOf { it.size }),
                left = {
                    if (fileItems.isNotEmpty() && chosen.size == fileItems.size) TextBtn(t("Deselect all")) { clearSelection() }
                    else TextBtn(t("Select all")) { selected = byPath.keys.toSet() }
                },
            ) {
                IconBtn(Lucide.Trash2, { if (chosen.isNotEmpty()) confirm = true }, tint = Lk.red, enabled = chosen.isNotEmpty())
            }
        } else {
            TopBar(
                title ?: path.substringAfterLast('/'),
                subtitle = items?.let { "$shortPath · ${SizeFormat.size(it.sumOf { i -> i.size })}" } ?: shortPath,
            )
        }
        val list = items
        when {
            list == null -> EmptyText(if (Store.scanning) t("Scanning… {files}", "files" to filesText(Store.scannedCount)) else t("Counting…"))
            list.isEmpty() -> Notice(Lucide.Folder, t("No files"))
            else -> PullToRefresh {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = rememberLazyListState(),
                    contentPadding = PaddingValues(bottom = 8.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
                ) {
                    items(list, key = { i -> if (i is FolderItem.Dir) "d:" + i.path else "f:" + (i as FolderItem.File).entry.path }) { i ->
                        when (i) {
                            is FolderItem.Dir -> DirRow(i, Modifier.clickable(enabled = !selecting) { Nav.push(Route.Folder(i.path)) })
                            is FolderItem.File -> FileRow(
                                i.entry, selecting = selecting, checked = i.entry.path in selected, installed = false, showFolder = false,
                                modifier = Modifier.combinedClickable(
                                    onClick = {
                                        if (selecting) selected = if (i.entry.path in selected) selected - i.entry.path else selected + i.entry.path
                                        else SystemActions.openFile(context, i.entry)
                                    },
                                    onLongClick = { selecting = true; selected = selected + i.entry.path },
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirm) {
        val close = { confirm = false }
        ConfirmDialog(t("Delete {files}?", "files" to filesText(chosen.size)), close) {
            chosen.take(3).forEach { Text(it.name, style = Lk.sansStyle(14.sp, color = Lk.text), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            if (chosen.size > 3) Text(t("and {files} more", "files" to filesText(chosen.size - 3)), style = Lk.sansStyle(14.sp, color = Lk.muted))
            Text(
                t("{size} will be deleted from the phone for good.", "size" to SizeFormat.size(chosen.sumOf { it.size })),
                style = Lk.sansStyle(13.sp, color = Lk.muted), modifier = Modifier.padding(top = 8.dp),
            )
            DialogButtons(t("Delete"), close) {
                close()
                val del = chosen
                scope.launch {
                    val failed = Store.delete(del)
                    clearSelection()
                    toast(if (failed == 0) t("Deleted: {files}", "files" to filesText(del.size)) else t("Could not delete: {files}", "files" to filesText(failed)))
                }
            }
        }
    }
}

/** A subfolder row: the folder icon, its name and number of files, its size; a chevron — it opens. */
@Composable
private fun DirRow(d: FolderItem.Dir, modifier: Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Lucide.Folder, null, Modifier.size(20.dp), tint = Lk.accent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(d.name, style = Lk.sansStyle(15.sp, FontWeight.Medium, Lk.white), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(filesText(d.files), style = Lk.monoStyle(12.sp, Lk.muted), maxLines = 1)
        }
        Spacer(Modifier.width(10.dp))
        Text(SizeFormat.size(d.size), style = Lk.monoStyle(13.sp, Lk.text))
        Icon(Lucide.ChevronRight, null, Modifier.padding(start = 6.dp).size(16.dp), tint = Lk.muted)
    }
}
