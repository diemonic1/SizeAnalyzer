package com.lokal.discat.ui

import com.lokal.discat.i18n.t
import android.content.Context
import androidx.activity.compose.BackHandler
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokal.discat.data.AppInfo
import com.lokal.discat.data.AppSort
import com.lokal.discat.data.AppStats
import com.lokal.discat.data.SizeFormat
import com.lokal.discat.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** App icons drawn once into bitmaps (the list scrolls without reloading them). */
object AppIcons {
    private val cache = ConcurrentHashMap<String, ImageBitmap>()

    /** Where an icon comes from; the demo build (src/demo) draws its own. */
    var source: (Context, String) -> Drawable = { context, pkg -> context.packageManager.getApplicationIcon(pkg) }

    fun load(context: Context, pkg: String, px: Int): ImageBitmap? = cache[pkg] ?: runCatching {
        val d = source(context, pkg)
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        d.setBounds(0, 0, px, px)
        d.draw(c)
        bmp.asImageBitmap().also { cache[pkg] = it }
    }.getOrNull()
}

@Composable
fun AppIcon(pkg: String, size: Dp) {
    val context = LocalContext.current
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { size.roundToPx() }
    val icon by produceState<ImageBitmap?>(null, pkg) { value = withContext(Dispatchers.IO) { AppIcons.load(context, pkg, px) } }
    Box(Modifier.size(size).clip(RoundedCornerShape(size / 4)).background(Lk.border)) {
        icon?.let { Image(it, null, Modifier.fillMaxSize()) }
    }
}

/** "3 ноября 2026" / "3 November 2026" in the interface language. */
private fun dateFormat() = SimpleDateFormat("d MMMM yyyy", Locale.forLanguageTag(com.lokal.discat.i18n.I18n.language))

/** "Последний запуск: 3 ноября 2026" or "нет данных" (the system forgets long unused apps). */
fun lastUsedText(app: AppInfo): String = app.lastUsed?.let { dateFormat().format(Date(it)) } ?: t("no data")

/**
 * The apps page (task, part 3): third-party apps with size, cache and last launch; the ones unused for more than
 * 14 days are marked. Opened from three places, only the starting sort differs.
 */
@Composable
fun AppsScreen(initialSort: AppSort) {
    // The sort and the place in the list are kept while the page is in the stack (App.kt): back from an app's page
    // or its uninstall, the list is where it was.
    var sort by rememberSaveable { mutableStateOf(initialSort) }
    val apps = Store.apps
    val sorted = remember(apps, sort) { apps?.let { sort.sort(it) } }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // The search by name (the magnifier top right): the found apps keep the chosen sort.
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    // The keyboard opens only on a tap on the magnifier, not when the page comes back.
    var focusNow by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(focusNow) { if (focusNow) { focus.requestFocus(); focusNow = false } }
    val shown = remember(sorted, query) {
        val q = query.trim()
        if (q.isEmpty()) sorted else sorted?.filter { it.label.contains(q, ignoreCase = true) }
    }
    fun closeSearch() {
        searching = false
        query = ""
    }
    BackHandler(enabled = searching) { closeSearch() }
    Column(Modifier.fillMaxSize()) {
        TopBar(
            t("Apps"),
            subtitle = apps?.let { "${it.size} · ${SizeFormat.size(Store.appsBytes)}" },
        ) {
            if (!searching) IconBtn(Lucide.Search, { searching = true; focusNow = true }, size = 20.dp)
        }
        if (searching) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                LkTextField(
                    query,
                    {
                        query = it
                        scope.launch { listState.scrollToItem(0) }
                    },
                    Modifier.weight(1f).focusRequester(focus),
                    placeholder = t("Search apps…"),
                )
                IconBtn(Lucide.X, { closeSearch() }, tint = Lk.muted, size = 20.dp)
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppSort.entries.forEach { s ->
                Chip(t(s.title), s == sort) {
                    // Another sort starts from the top (the list would otherwise keep the item that was on top).
                    if (s != sort) {
                        sort = s
                        scope.launch { listState.scrollToItem(0) }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Lk.border))
        when {
            sorted == null || shown == null -> EmptyText(t("Counting…"))
            sorted.isEmpty() -> Notice(Lucide.LayoutGrid, t("No third-party apps"))
            shown.isEmpty() -> EmptyText(t("Nothing found"))
            else -> PullToRefresh {
                LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
                    items(shown, key = { it.pkg }) { app -> AppRow(app) }
                }
            }
        }
    }
}

/** "Version 1.0.40" row of Video Player's settings: the name on the left, the value in DM Mono on the right. */
@Composable
private fun InfoRow(name: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = Lk.sansStyle(15.sp), modifier = Modifier.weight(1f))
        Text(value, style = Lk.monoStyle(13.sp, Lk.text))
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape)
            .then(if (selected) Modifier.background(Lk.accent) else Modifier.border(1.dp, Lk.border2, CircleShape))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(text, style = Lk.sansStyle(13.sp, FontWeight.Medium, if (selected) Lk.onAccent else Lk.text))
    }
}

@Composable
private fun AppRow(app: AppInfo) {
    Row(
        Modifier.fillMaxWidth().clickable { Nav.push(Route.AppDetail(app.pkg)) }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app.pkg, 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(app.label, style = Lk.sansStyle(15.sp, FontWeight.Medium, Lk.white), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (AppStats.isRare(app)) {
                    Spacer(Modifier.width(6.dp))
                    Badge("> " + daysText(AppStats.RARE_DAYS.toLong()), Lk.red)
                }
            }
            Text(t("Size {size} · cache {cache}", "size" to SizeFormat.size(app.size), "cache" to SizeFormat.size(app.cache)), style = Lk.sansStyle(12.sp, color = Lk.muted))
            Text(t("Last opened: {date}", "date" to lastUsedText(app)), style = Lk.sansStyle(12.sp, color = Lk.subtle))
        }
    }
}

/**
 * One app (task, part 3): "Удалить" opens the system uninstall dialog, "Очистить кеш" the system app page. The data
 * is read again on return (MainActivity.onResume → Store); an app that is gone closes its page.
 */
@Composable
fun AppDetailScreen(pkg: String) {
    val context = LocalContext.current
    val apps = Store.apps
    val app = apps?.firstOrNull { it.pkg == pkg }
    // Uninstalled: the fresh list no longer has it.
    LaunchedEffect(apps) {
        if (apps != null && app == null && !AppStats.isInstalled(context, pkg)) {
            toast(t("The app is uninstalled"))
            Nav.back()
        }
    }
    // Apps without a launcher screen (services, keyboards) have nothing to launch.
    val canLaunch = remember(pkg) { SystemActions.canLaunch(context, pkg) }
    Column(Modifier.fillMaxSize()) {
        TopBar(app?.label ?: t("App"))
        if (app == null) {
            EmptyText(t("Counting…"))
            return@Column
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(vertical = 16.dp)) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app.pkg, 64.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(app.label, style = Lk.sansStyle(18.sp, FontWeight.SemiBold, Lk.white))
                    Text(app.pkg, style = Lk.monoStyle(12.sp))
                    if (AppStats.isRare(app)) Row(Modifier.padding(top = 4.dp)) { Badge(t("Not opened for more than {days}", "days" to daysText(AppStats.RARE_DAYS.toLong())), Lk.red) }
                }
            }
            // Flat rows as Video Player's settings "About → Version".
            SectionLabel(t("Storage"), Modifier.padding(top = 20.dp))
            InfoRow(t("Size"), SizeFormat.size(app.size))
            InfoRow(t("Cache"), SizeFormat.size(app.cache))
            InfoRow(t("Last opened"), lastUsedText(app))
            Spacer(Modifier.height(20.dp))
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (canLaunch) PillButton(t("Launch"), filled = true) { SystemActions.launch(context, app.pkg) }
                PillButton(t("Clear cache"), filled = !canLaunch) { SystemActions.appSettings(context, app.pkg) }
                PillButton(t("Uninstall")) { SystemActions.uninstall(context, app.pkg) }
            }
            Spacer(Modifier.height(6.dp))
            Hint(
                t("“Clear cache” opens the system page of the app: there, Storage → Clear cache. Back here, the sizes update by themselves (the system sometimes updates the cache a little later)."),
            )
        }
    }
}
