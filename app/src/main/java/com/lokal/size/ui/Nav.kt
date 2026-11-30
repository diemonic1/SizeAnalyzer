package com.lokal.size.ui

import androidx.compose.runtime.mutableStateListOf
import com.lokal.size.data.AppSort
import com.lokal.size.data.CategoryKey

/** The pages of the app. */
sealed class Route {
    data object Home : Route()
    /** A file list: a category's files ([key]), or all files by size ([key] null: "Самые большие файлы"). */
    data class Files(val key: CategoryKey?) : Route()
    /** The apps page with its starting sort (task, part 3). */
    data class Apps(val sort: AppSort) : Route()
    data class AppDetail(val pkg: String) : Route()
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
