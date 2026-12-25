package com.lokal.discat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import com.lokal.discat.data.Perms
import com.lokal.discat.data.Prefs
import com.lokal.discat.data.Store

@Composable
fun App() {
    // Every open page keeps its state (scroll, sort, selection) here while it is in the stack: Back returns to the
    // same place (the user's request, 2026-11-29). Above key(language), so a language change keeps it too.
    val saved = rememberSaveableStateHolder()
    DisposableEffect(saved) {
        Nav.onClosed = { saved.removeState(it) }
        onDispose { Nav.onClosed = {} }
    }
    Box(Modifier.fillMaxSize().background(Lk.bg)) {
        // Another language: every text and size is drawn again (sizes read SizeFormat.english, not Compose state).
        key(Prefs.language) {
            if (Perms.allGranted) Pages(saved) else PermissionsScreen()
        }
    }
}

@Composable
private fun Pages(saved: SaveableStateHolder) {
    // Both permissions were just given: the first scan starts.
    LaunchedEffect(Unit) { Store.onResume() }
    BackHandler(enabled = Nav.canGoBack) { Nav.back() }
    val entry = Nav.entry
    val route = entry.route
    // Each page in the stack has its own state, restored when it is on top again.
    key(entry.id) {
        saved.SaveableStateProvider(entry.id) {
            when (route) {
                Route.Home -> HomeScreen()
                is Route.Files -> FileListScreen(route.key, route.hideExcluded)
                Route.Recent -> FileListScreen(null, hideExcluded = true, recent = true)
                is Route.Folder -> FolderScreen(route.path, route.title)
                is Route.Apps -> AppsScreen(route.sort)
                is Route.AppDetail -> AppDetailScreen(route.pkg)
                Route.Duplicates -> DuplicatesScreen()
                Route.History -> HistoryScreen()
                Route.Settings -> SettingsScreen(null)
                is Route.SettingsPage -> SettingsScreen(route.section)
            }
        }
    }
}
