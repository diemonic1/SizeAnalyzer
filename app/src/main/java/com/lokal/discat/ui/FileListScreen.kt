package com.lokal.discat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokal.discat.data.AppStats
import com.lokal.discat.data.Builtin
import com.lokal.discat.data.CategoryKey
import com.lokal.discat.data.FileEntry
import com.lokal.discat.data.FileTypes
import com.lokal.discat.data.Installers
import com.lokal.discat.data.SizeFormat
import com.lokal.discat.data.Store
import com.lokal.discat.i18n.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A file list (task, part 5): a category's files or all files ([key] null), big first; [recent] — all files,
 * the newest on the phone first, with their dates. Tap — open in the default
 * app; long press — selection mode with circles and checks; "Выбрать все" / "Отменить все" top left; Back clears
 * the selection; the bin top right deletes the selected files for good after a confirmation.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileListScreen(key: CategoryKey?, hideExcluded: Boolean, recent: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val analysis = Store.analysis
    val all: List<FileEntry> = when {
        analysis == null -> emptyList()
        recent -> analysis.newest
        key == null -> analysis.biggest
        else -> analysis.files(key)
    }
    val files = if (hideExcluded) Store.visible(all) else all
    val listState = rememberLazyListState()
    // The list keeps its place by the first row's key, which would hide the files just added above it: at the top it
    // stays at the top.
    DisposableEffect(files) {
        if (recent && listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) listState.requestScrollToItem(0)
        onDispose {}
    }
    var selecting by remember { mutableStateOf(false) }
    // Paths of the selected files (a state map: Compose sees every change).
    val selected = remember { mutableStateMapOf<String, Boolean>() }
    var confirm by remember { mutableStateOf(false) }
    // "Очистить корзину" without Samsung's My Files: every file of the trash at once, after the same confirmation.
    var confirmEmpty by remember { mutableStateOf(false) }
    val isTrash = key == CategoryKey.Std(Builtin.TRASH)
    // With My Files the trash is emptied there: deleting its files here leaves its own list behind (2026-11-29).
    val samsungTrash = remember { isTrash && SystemActions.canOpenSamsungTrash(context) }

    fun clearSelection() {
        selected.clear()
        selecting = false
    }
    // Files deleted elsewhere drop out of the selection.
    LaunchedEffect(files) {
        val present = files.mapTo(HashSet()) { it.path }
        selected.keys.filter { it !in present }.forEach { selected.remove(it) }
    }
    BackHandler(enabled = selecting) { clearSelection() }

    // "Уже установлено" for installer files: read in the background, shown as they come.
    val installed = remember { mutableStateMapOf<String, Boolean>() }
    val isInstallers = key == CategoryKey.Std(Builtin.INSTALLERS)
    LaunchedEffect(files, isInstallers) {
        val list = if (isInstallers) files else files.filter { it.ext in FileTypes.INSTALLERS }.take(200)
        for (f in list) {
            if (installed.containsKey(f.path)) continue
            val yes = withContext(Dispatchers.IO) { Installers.packageOf(context, f)?.let { AppStats.isInstalled(context, it) } ?: false }
            installed[f.path] = yes
        }
    }

    val allSelected = files.isNotEmpty() && selected.size == files.size
    Column(Modifier.fillMaxSize()) {
        if (selecting) {
            TopBar(
                t("Selected: {n}", "n" to selected.size),
                subtitle = SizeFormat.size(files.filter { selected.containsKey(it.path) }.sumOf { it.size }),
                left = {
                    if (allSelected) TextBtn(t("Deselect all")) { clearSelection() }
                    else TextBtn(t("Select all")) { files.forEach { selected[it.path] = true } }
                },
            ) {
                IconBtn(Lucide.Trash2, { if (selected.isNotEmpty()) confirm = true }, tint = Lk.red, enabled = selected.isNotEmpty())
            }
        } else {
            TopBar(
                if (recent) t("Recently added") else categoryTitle(key),
                subtitle = analysis?.let { "${filesText(files.size)} · ${SizeFormat.size(files.sumOf { it.size })}" },
            ) {
                when {
                    samsungTrash -> OpenOutsideBtn(t("Empty")) { SystemActions.openSamsungTrash(context) }
                    isTrash && files.isNotEmpty() -> IconBtn(Lucide.Trash2, { confirmEmpty = true }, tint = Lk.red)
                }
            }
        }
        when {
            analysis == null -> EmptyText(if (Store.scanning) t("Scanning… {files}", "files" to filesText(Store.scannedCount)) else t("Counting…"))
            files.isEmpty() ->
                if (key == CategoryKey.Std(Builtin.TRASH)) Notice(Lucide.Trash2, t("The trash is empty"), t("Files deleted in the gallery and other apps show up here."))
                else Notice(Lucide.File, t("No files"))
            else -> PullToRefresh { LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = PaddingValues(bottom = 8.dp) + WindowNavPadding()) {
                items(files, key = { it.path }) { f ->
                    FileRow(
                        f,
                        selecting = selecting,
                        checked = selected.containsKey(f.path),
                        installed = installed[f.path] == true,
                        date = if (recent) f.added else null,
                        modifier = Modifier.combinedClickable(
                            onClick = {
                                if (selecting) {
                                    if (selected.containsKey(f.path)) selected.remove(f.path) else selected[f.path] = true
                                } else {
                                    SystemActions.openFile(context, f)
                                }
                            },
                            onLongClick = {
                                selecting = true
                                selected[f.path] = true
                            },
                        ),
                    )
                }
            } }
        }
    }

    if (confirm || confirmEmpty) {
        val chosen = if (confirmEmpty) files else files.filter { selected.containsKey(it.path) }
        val close = { confirm = false; confirmEmpty = false }
        val title = if (confirmEmpty) t("Empty the trash?") else t("Delete {files}?", "files" to filesText(chosen.size))
        // As Video Player's "Delete the video?" (ui/VideoDialogs.kt DeleteDialog).
        ConfirmDialog(title, close) {
            chosen.take(3).forEach { Text(it.name, style = Lk.sansStyle(14.sp, color = Lk.text), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            if (chosen.size > 3) Text(t("and {files} more", "files" to filesText(chosen.size - 3)), style = Lk.sansStyle(14.sp, color = Lk.muted))
            Text(
                t("{size} will be deleted from the phone for good.", "size" to SizeFormat.size(chosen.sumOf { it.size })),
                style = Lk.sansStyle(13.sp, color = Lk.muted), modifier = Modifier.padding(top = 8.dp),
            )
            DialogButtons(t("Delete"), close) {
                close()
                scope.launch {
                    val failed = Store.delete(chosen)
                    clearSelection()
                    toast(if (failed == 0) t("Deleted: {files}", "files" to filesText(chosen.size)) else t("Could not delete: {files}", "files" to filesText(failed)))
                }
            }
        }
    }
}

/** A top bar button that leaves the app: the word and an arrow out ("Очистить ↗"). */
@Composable
private fun OpenOutsideBtn(text: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(CircleShape).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = Lk.sansStyle(14.sp, FontWeight.Medium, Lk.text))
        Spacer(Modifier.width(6.dp))
        Icon(Lucide.ExternalLink, null, Modifier.size(18.dp), tint = Lk.text)
    }
}

@Composable
private fun WindowNavPadding(): PaddingValues = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues()

private operator fun PaddingValues.plus(other: PaddingValues): PaddingValues = PaddingValues(
    start = 0.dp, end = 0.dp,
    top = calculateTopPadding() + other.calculateTopPadding(),
    bottom = calculateBottomPadding() + other.calculateBottomPadding(),
)

fun fileIconOf(f: FileEntry) = when (FileTypes.typeOf(f.ext)) {
    Builtin.VIDEO -> Lucide.Film
    Builtin.AUDIO -> Lucide.Music
    Builtin.IMAGES -> Lucide.Image
    Builtin.INSTALLERS -> Lucide.Package
    Builtin.DOCUMENTS -> Lucide.FileText
    else -> Lucide.File
}

/** A file's preview (or type icon) in a 24dp box: the main page's top lists line up with app icons. */
@Composable
fun FileTypeIcon(f: FileEntry) {
    FileThumb(f, 24.dp)
}

@Composable
fun FileRow(f: FileEntry, selecting: Boolean, checked: Boolean, installed: Boolean, modifier: Modifier, showFolder: Boolean = true, date: Long? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (selecting) {
            SelectCircle(checked)
            Spacer(Modifier.width(12.dp))
        }
        FileThumb(f)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, style = Lk.sansStyle(15.sp, FontWeight.Medium, Lk.white), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (showFolder) Text(f.shownFolder.removePrefix("/storage/emulated/0").ifEmpty { "/" }, style = Lk.monoStyle(12.sp, Lk.muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (date != null) Text(SizeFormat.fileDate(date), style = Lk.monoStyle(12.sp, Lk.subtle), maxLines = 1)
            if (installed) Row(Modifier.padding(top = 3.dp)) { Badge(t("Already installed"), Lk.green) }
        }
        Spacer(Modifier.width(10.dp))
        Text(SizeFormat.size(f.size), style = Lk.monoStyle(13.sp, Lk.text))
    }
}
