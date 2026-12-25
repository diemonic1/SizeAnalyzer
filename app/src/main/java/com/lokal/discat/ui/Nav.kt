package com.lokal.discat.ui

import androidx.compose.runtime.mutableStateListOf
import com.lokal.discat.data.AppSort
import com.lokal.discat.data.CategoryKey

/** The pages of the app. */
sealed class Route {
    data object Home : Route()
    /**
     * A file list: a category's files ([key]), or all files by size ([key] null: "Самые большие файлы").
     * [hideExcluded]: opened from a main page tile, not from "Категории" — the excluded folders' files are left out.
     */
    data class Files(val key: CategoryKey?, val hideExcluded: Boolean = true) : Route()
    /** All files by the time they appeared on the phone, new first ("Недавно добавленные"). */
    data object Recent : Route()
    /** A folder's subfolders and files sorted together by size ([title]: an own category's name for its folder). */
    data class Folder(val path: String, val title: String? = null) : Route()
    /** The apps page with its starting sort (task, part 3). */
    data class Apps(val sort: AppSort) : Route()
    data class AppDetail(val pkg: String) : Route()
    /** All duplicates, by similarity. */
    data object Duplicates : Route()
    /** The storage cards of the past scans. */
    data object History : Route()
    data object Settings : Route()
    data class SettingsPage(val section: SettingsSection) : Route()
}

/**
 * A page in the stack. [id] is unique for the app's life: the page's saved state (scroll, sort, fields) is kept
 * under it while the page is in the stack, and dropped when the page is closed (App.kt).
 */
class NavEntry(val id: Long, val route: Route)

/** The page stack; the main page is always at the bottom. */
object Nav {
    // Ids from the clock: a state saved before the process was killed never matches a new page.
    private var nextId = System.currentTimeMillis()
    private val stack = mutableStateListOf(NavEntry(nextId++, Route.Home))

    val entry: NavEntry get() = stack.last()
    val current: Route get() = stack.last().route
    val canGoBack: Boolean get() = stack.size > 1

    /** Called with the id of every page that is closed, so its saved state is dropped. */
    var onClosed: (Long) -> Unit = {}

    fun push(route: Route) {
        stack.add(NavEntry(nextId++, route))
    }

    /** The house button: straight to the main page. */
    fun home() {
        while (stack.size > 1) onClosed(stack.removeAt(stack.lastIndex).id)
    }

    fun back() {
        if (stack.size > 1) onClosed(stack.removeAt(stack.lastIndex).id)
    }
}
