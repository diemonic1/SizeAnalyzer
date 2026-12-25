package com.lokal.discat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokal.discat.data.AppSort
import com.lokal.discat.data.AppStats
import com.lokal.discat.data.Builtin
import com.lokal.discat.data.CategoryKey
import com.lokal.discat.data.DistKind
import com.lokal.discat.data.DistRow
import com.lokal.discat.data.Prefs
import com.lokal.discat.data.SizeFormat
import com.lokal.discat.data.StorageNumbers
import com.lokal.discat.data.Store
import com.lokal.discat.i18n.t

/** Colours and icons of the categories (the same in the list and in "Реальное распределение"). */
object CatStyle {
    fun color(kind: DistKind, customIndex: Int = 0): Color = when (kind) {
        DistKind.TRASH -> Lk.red
        DistKind.INSTALLERS -> Color(0xFFFF9F43)
        DistKind.CUSTOM -> CUSTOM_COLORS[customIndex % CUSTOM_COLORS.size]
        DistKind.VIDEO -> Color(0xFFFFD6F0)
        DistKind.AUDIO -> Color(0xFF7C6AFF)
        DistKind.IMAGES -> Color(0xFF57B8FF)
        DistKind.DOCUMENTS -> Color(0xFFFFEC57)
        DistKind.DOWNLOADS -> Color(0xFFC8FF57)
        DistKind.OTHER -> Color(0xFF888888)
        DistKind.APPS -> Color(0xFF57FFEC)
        // Sand: grey would merge with the dark background.
        DistKind.SYSTEM -> Color(0xFFD4A373)
    }

    private val CUSTOM_COLORS = listOf(Color(0xFF57FFD4), Color(0xFFFF57C8), Color(0xFFE0BCD3), Color(0xFF4AA5E8))

    fun kind(b: Builtin): DistKind = when (b) {
        Builtin.VIDEO -> DistKind.VIDEO
        Builtin.AUDIO -> DistKind.AUDIO
        Builtin.IMAGES -> DistKind.IMAGES
        Builtin.INSTALLERS -> DistKind.INSTALLERS
        Builtin.DOCUMENTS -> DistKind.DOCUMENTS
        Builtin.APPS -> DistKind.APPS
        Builtin.SYSTEM -> DistKind.SYSTEM
        Builtin.TRASH -> DistKind.TRASH
        Builtin.DOWNLOADS -> DistKind.DOWNLOADS
    }

    fun icon(b: Builtin): ImageVector = when (b) {
        Builtin.VIDEO -> Lucide.Film
        Builtin.AUDIO -> Lucide.Music
        Builtin.IMAGES -> Lucide.Image
        Builtin.INSTALLERS -> Lucide.Package
        Builtin.DOCUMENTS -> Lucide.FileText
        Builtin.APPS -> Lucide.LayoutGrid
        Builtin.SYSTEM -> Lucide.Cpu
        Builtin.TRASH -> Lucide.Trash2
        Builtin.DOWNLOADS -> Lucide.Download
    }
}

/** The title of a category's file list. */
fun categoryTitle(key: CategoryKey?): String = when (key) {
    null -> t("Biggest files")
    is CategoryKey.Std -> t(key.builtin.title)
    is CategoryKey.Custom -> Prefs.customs.firstOrNull { it.id == key.id }?.name ?: t("Category")
}

/** A distribution row's name: a standard row through t(), an own category as the user named it. */
fun rowLabel(r: DistRow): String = if (r.kind == DistKind.CUSTOM) r.label else t(r.label)

/** "{n} files" in the current language. */
fun filesText(n: Int): String = t("{n} file|{n} files", "n" to n)

fun daysText(n: Long): String = t("{n} day|{n} days", "n" to n)

private class CatItem(val key: CategoryKey, val title: String, val color: Color, val bytes: Long?)

/** The main page: the tiles (task, part 1). */
@Composable
fun HomeScreen() {
    Column(Modifier.fillMaxSize()) {
        TopBar(
            t("Storage"),
            subtitle = if (Store.scanning) t("Scanning… {files}", "files" to filesText(Store.scannedCount)) else null,
            left = null,
        ) {
            IconBtn(if (Store.scanning) Lucide.LoaderCircle else Lucide.RefreshCw, { Store.refreshAll() }, enabled = !Store.scanning, size = 20.dp)
            IconBtn(Lucide.History, { Nav.push(Route.History) }, size = 20.dp)
            IconBtn(Lucide.Settings, { Nav.push(Route.Settings) }, size = 20.dp)
        }
        PullToRefresh(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(vertical = 6.dp)) {
                FreeTile()
                CategoriesTile()
                InstallersTile()
                BiggestTile()
                RecentTile()
                DuplicatesTile()
                RareAppsTile()
                CacheAppsTile()
                TrashTile()
                DistributionTile()
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun Loading() {
    Text(t("Counting…"), style = Lk.sansStyle(14.sp, color = Lk.muted))
}

@Composable
private fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, style = Lk.sansStyle(14.sp, color = Lk.muted), modifier = modifier)
}

private val FREE_YELLOW = Color(0xFFFFD84D)

/**
 * The colour of the free space: white while up to 90 % of the storage is used, then it turns yellow (95 % used)
 * and red as it gets close to full (the user's request, 2026-11-29).
 */
fun freeColor(used: Long, total: Long): Color {
    val u = if (total <= 0) 0f else (used.toDouble() / total).toFloat()
    return when {
        u <= 0.90f -> Lk.white
        u <= 0.95f -> lerp(Lk.white, FREE_YELLOW, (u - 0.90f) / 0.05f)
        else -> lerp(FREE_YELLOW, Lk.red, ((u - 0.95f) / 0.05f).coerceIn(0f, 1f))
    }
}

@Composable
private fun FreeTile() {
    val s = Store.storage
    if (s == null) Tile(t("Free space"), Lucide.HardDrive, null) { Loading() }
    else StorageCard(t("Free space"), s)
}

/** The free space card: the main page's first tile, and a card of the history page under its time. */
@Composable
fun StorageCard(title: String, s: StorageNumbers, extra: @Composable ColumnScope.() -> Unit = {}) {
    Tile(title, Lucide.HardDrive, null) {
        val color = freeColor(s.used, s.total)
        Text(SizeFormat.percent(s.free, s.total), style = Lk.sansStyle(28.sp, FontWeight.SemiBold, color))
        Text(t("free"), style = Lk.sansStyle(13.sp, color = Lk.muted))
        Spacer(Modifier.height(10.dp))
        // The used part in the accent while there's room, then in the warning colour.
        UsageBar(listOf(s.used.toFloat() to (if (color == Lk.white) Lk.accent else color), s.free.toFloat() to Lk.border2))
        Spacer(Modifier.height(12.dp))
        // free + used = total, each word under its number; the used share next to "used" ("занято • 98,78 %").
        Row(verticalAlignment = Alignment.Top) {
            Figure(SizeFormat.size(s.free), color) { Caption(t("free")) }
            Sign("+")
            Figure(SizeFormat.size(s.used), Lk.text) {
                Caption(t("used"))
                Dot()
                Caption(SizeFormat.percent(s.used, s.total))
            }
            Sign("=")
            Figure(SizeFormat.size(s.total), Lk.text) { Caption(t("total")) }
        }
        extra()
    }
}

@Composable
private fun Figure(value: String, color: Color, caption: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = Lk.monoStyle(14.sp, color))
        Row(verticalAlignment = Alignment.CenterVertically) { caption() }
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, style = Lk.sansStyle(12.sp, color = Lk.subtle))
}

/** A round dot between words, drawn (not a "·" glyph) so it sits exactly in the middle of the line. */
@Composable
private fun Dot() {
    Box(Modifier.padding(horizontal = 6.dp).size(3.dp).clip(CircleShape).background(Lk.subtle))
}

@Composable
private fun Sign(text: String) {
    Text(text, style = Lk.monoStyle(14.sp, Lk.muted), modifier = Modifier.padding(horizontal = 8.dp))
}

/** A bar split in parts by their weights (Video Player DataSettings: 10dp high, 5dp corners on the card colour). */
@Composable
private fun UsageBar(parts: List<Pair<Float, Color>>) {
    Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Lk.card)) {
        parts.filter { it.first > 0f }.forEach { (w, c) -> Box(Modifier.weight(w).fillMaxHeight().background(c)) }
    }
}

@Composable
private fun CategoriesTile() {
    Tile(t("Categories"), Lucide.LayoutGrid, null) {
        val analysis = Store.analysis
        val dist = Store.distribution()
        val customs = Prefs.customs
        val items = Builtin.entries.map { b ->
            val key = CategoryKey.Std(b)
            val bytes = when (b) {
                Builtin.APPS -> Store.apps?.let { Store.appsBytes }
                Builtin.SYSTEM -> dist?.firstOrNull { it.kind == DistKind.SYSTEM }?.bytes ?: dist?.let { 0L }
                else -> analysis?.bytes(key)
            }
            CatItem(key, t(b.title), CatStyle.color(CatStyle.kind(b)), bytes)
        } + customs.mapIndexed { i, c ->
            val key = CategoryKey.Custom(c.id)
            CatItem(key, c.name, CatStyle.color(DistKind.CUSTOM, i), analysis?.bytes(key))
        }
        // The share of the whole storage, as "Реальное распределение" counts it (every file once, so the parts
        // never add up to more than the phone has), the free space last.
        val s = Store.storage
        if (dist != null && s != null) {
            UsageBar(distributionColors(dist).map { (r, c) -> r.bytes.toFloat() to c } + (s.free.toFloat() to Lk.border2))
            Spacer(Modifier.height(8.dp))
        }
        // Big first; the ones still being counted at the end.
        items.sortedByDescending { it.bytes ?: -1L }.forEachIndexed { i, item ->
            if (i > 0) Hairline()
            TileRow(item.title, item.bytes?.let { SizeFormat.size(it) } ?: "…", dot = item.color) { openCategory(item.key) }
        }
    }
}

/** A one-pixel, barely visible white line between rows. */
@Composable
fun Hairline() {
    val px = with(LocalDensity.current) { 1f.toDp() }
    Box(Modifier.fillMaxWidth().height(px).background(Color.White.copy(alpha = 0.07f)))
}

/** The distribution rows with their colours (the same in every bar). */
private fun distributionColors(rows: List<DistRow>): List<Pair<DistRow, Color>> {
    var customIndex = 0
    return rows.map { r -> r to CatStyle.color(r.kind, if (r.kind == DistKind.CUSTOM) customIndex++ else 0) }
}

fun openCategory(key: CategoryKey) {
    when {
        key == CategoryKey.Std(Builtin.APPS) -> Nav.push(Route.Apps(AppSort.SIZE))
        key == CategoryKey.Std(Builtin.SYSTEM) -> toast(t("“System” only has a size: these files are hidden from apps"))
        key is CategoryKey.Custom -> {
            val c = Prefs.customs.firstOrNull { it.id == key.id }
            // A folder category opens as the folder: its subfolders and files by size.
            if (c?.folder != null) Nav.push(Route.Folder(c.folder, c.name)) else Nav.push(Route.Files(key, hideExcluded = false))
        }
        else -> Nav.push(Route.Files(key, hideExcluded = false))
    }
}

@Composable
private fun InstallersTile() {
    val key = CategoryKey.Std(Builtin.INSTALLERS)
    Tile(t("Installer files"), Lucide.Package, { Nav.push(Route.Files(key)) }) {
        val a = Store.analysis
        if (a == null) { Loading(); return@Tile }
        val list = Store.visible(a.files(key))
        if (list.isEmpty()) Muted(t("No installer files"))
        else {
            Text(SizeFormat.size(list.sumOf { it.size }), style = Lk.sansStyle(22.sp, FontWeight.SemiBold, Lk.white))
            Text(t("{files}: APK, XAPK and the like", "files" to filesText(list.size)), style = Lk.sansStyle(13.sp, color = Lk.muted))
        }
    }
}

@Composable
private fun BiggestTile() {
    Tile(t("Biggest files"), Lucide.File, { Nav.push(Route.Files(null)) }) {
        val a = Store.analysis
        if (a == null) { Loading(); return@Tile }
        val biggest = Store.visible(a.biggest)
        if (biggest.isEmpty()) Muted(t("No files"))
        biggest.take(5).forEach { f -> TileRow(f.name, SizeFormat.size(f.size), icon = { FileTypeIcon(f) }) }
    }
}

@Composable
private fun RecentTile() {
    Tile(t("Recently added"), Lucide.FilePlus, { Nav.push(Route.Recent) }) {
        val a = Store.analysis
        if (a == null) { Loading(); return@Tile }
        val newest = Store.visible(a.newest)
        if (newest.isEmpty()) Muted(t("No files"))
        newest.take(5).forEach { f -> TileRow(f.name, SizeFormat.fileDate(f.added), icon = { FileTypeIcon(f) }) }
    }
}

@Composable
private fun RareAppsTile() {
    Tile(t("Rarely used apps"), Lucide.Clock, { Nav.push(Route.Apps(AppSort.UNUSED)) }) {
        val apps = Store.apps
        if (apps == null) { Loading(); return@Tile }
        val rare = AppSort.UNUSED.sort(apps.filter { AppStats.isRare(it) })
        val days = daysText(AppStats.RARE_DAYS.toLong())
        if (rare.isEmpty()) {
            Muted(t("None: every app was opened in the last {days}", "days" to days))
            return@Tile
        }
        Text(t("Not opened for more than {days}: {n}", "days" to days, "n" to rare.size), style = Lk.sansStyle(13.sp, color = Lk.muted), modifier = Modifier.padding(bottom = 4.dp))
        rare.take(5).forEach { app ->
            val d = AppStats.daysUnused(app)
            TileRow(app.label, d?.let { t("{days} ago", "days" to daysText(it)) } ?: t("long ago"), icon = { AppIcon(app.pkg, 24.dp) }) { Nav.push(Route.AppDetail(app.pkg)) }
        }
    }
}

@Composable
private fun CacheAppsTile() {
    Tile(t("Apps with the biggest cache"), Lucide.Database, { Nav.push(Route.Apps(AppSort.CACHE)) }) {
        val apps = Store.apps
        if (apps == null) { Loading(); return@Tile }
        val top = AppSort.CACHE.sort(apps).filter { it.cache > 0 }.take(5)
        if (top.isEmpty()) Muted(t("No cache"))
        top.forEach { app -> TileRow(app.label, SizeFormat.size(app.cache), icon = { AppIcon(app.pkg, 24.dp) }) { Nav.push(Route.AppDetail(app.pkg)) } }
    }
}

@Composable
private fun TrashTile() {
    val key = CategoryKey.Std(Builtin.TRASH)
    Tile(t("Trash"), Lucide.Trash2, { Nav.push(Route.Files(key)) }) {
        val a = Store.analysis
        if (a == null) { Loading(); return@Tile }
        val list = Store.visible(a.files(key))
        if (list.isEmpty()) Muted(t("The trash is empty"))
        else {
            Text(SizeFormat.size(list.sumOf { it.size }), style = Lk.sansStyle(22.sp, FontWeight.SemiBold, Lk.white))
            Text(t("{files} marked for deletion", "files" to filesText(list.size)), style = Lk.sansStyle(13.sp, color = Lk.muted))
        }
    }
}

@Composable
private fun DistributionTile() {
    Tile(t("Real distribution"), Lucide.ChartPie, null) {
        val rows = Store.distribution()
        val s = Store.storage
        if (rows == null || s == null) { Loading(); return@Tile }
        Muted(t("Every file is counted once; the rows add up to the used space ({size}).", "size" to SizeFormat.size(s.used)))
        Spacer(Modifier.height(10.dp))
        val colored = distributionColors(rows)
        UsageBar(colored.map { (r, c) -> r.bytes.toFloat() to c })
        Spacer(Modifier.height(8.dp))
        // Rows as Video Player's "Кеш и данные": mark, name, size, share.
        colored.forEach { (r, c) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
                ColorMark(c)
                Spacer(Modifier.width(8.dp))
                Text(rowLabel(r), style = Lk.sansStyle(15.sp, FontWeight.Medium, Lk.white), modifier = Modifier.weight(1f))
                Text(SizeFormat.size(r.bytes), style = Lk.monoStyle(13.sp, Lk.text))
                Text(SizeFormat.percent(r.bytes, s.used), style = Lk.monoStyle(12.sp, Lk.muted), modifier = Modifier.width(72.dp).padding(start = 8.dp))
            }
        }
    }
}

/** "Ищу дубликаты… 120 из 800" while the search runs. */
fun dupProgressText(): String? {
    val p = Store.dupProgress ?: return null
    val what = if (p.stage == 1) t("Comparing files…") else t("Comparing photos…")
    return if (p.total > 0) t("{what} {done} of {total}", "what" to what, "done" to p.done, "total" to p.total) else what
}

/** "97 %" of a group. */
fun similarityText(pct: Int): String = "$pct %"

@Composable
private fun DuplicatesTile() {
    Tile(t("Duplicates"), Lucide.Copy, { Nav.push(Route.Duplicates) }) {
        val r = Store.visibleDuplicates
        val progress = dupProgressText()
        if (r == null) { Muted(progress ?: t("Counting…")); return@Tile }
        if (r.groups.isEmpty()) { Muted(progress ?: t("No duplicates")); return@Tile }
        Text(SizeFormat.size(r.extra), style = Lk.sansStyle(22.sp, FontWeight.SemiBold, Lk.white))
        Text(
            t("{groups}: this much can be freed", "groups" to groupsText(r.groups.size)),
            style = Lk.sansStyle(13.sp, color = Lk.muted), modifier = Modifier.padding(bottom = 4.dp),
        )
        if (progress != null) Text(progress, style = Lk.monoStyle(11.sp, Lk.subtle), modifier = Modifier.padding(bottom = 4.dp))
        r.groups.take(5).forEach { g ->
            TileRow(
                "${g.keep.name} ×${g.files.size}",
                "${similarityText(g.similarity)} · ${SizeFormat.size(g.extra)}",
                icon = { FileTypeIcon(g.keep) },
            )
        }
    }
}

fun groupsText(n: Int): String = t("{n} group|{n} groups", "n" to n)
