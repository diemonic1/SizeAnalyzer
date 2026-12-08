package com.lokal.discat.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokal.discat.BuildConfig
import com.lokal.discat.data.CustomCategory
import com.lokal.discat.data.Perms
import com.lokal.discat.data.Prefs
import com.lokal.discat.i18n.t

/** A page of the settings; [title] is the English phrase (Video Player ui/Settings.kt SettingsSection). */
enum class SettingsSection(val title: String) {
    CATEGORIES("Own categories"),
    EXCLUSIONS("Exclusions"),
    LANGUAGE("Language"),
    LOOK("Appearance"),
}

private fun iconOf(s: SettingsSection): ImageVector = when (s) {
    SettingsSection.CATEGORIES -> Lucide.Tag
    SettingsSection.EXCLUSIONS -> Lucide.EyeOff
    SettingsSection.LANGUAGE -> Lucide.Languages
    SettingsSection.LOOK -> Lucide.Palette
}

/** The settings list ([section] null) or one of its pages, laid out as Video Player's settings. */
@Composable
fun SettingsScreen(section: SettingsSection?) {
    Column(Modifier.fillMaxSize()) {
        TopBar(if (section == null) t("Settings") else t(section.title))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            when (section) {
                null -> SettingsMenu()
                SettingsSection.CATEGORIES -> CategorySettings()
                SettingsSection.EXCLUSIONS -> ExclusionSettings()
                SettingsSection.LANGUAGE -> LanguageSettings()
                SettingsSection.LOOK -> LookSettings()
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SettingsMenu() {
    Spacer(Modifier.height(4.dp))
    for (s in SettingsSection.entries) {
        Row(
            Modifier.fillMaxWidth().clickable { Nav.push(Route.SettingsPage(s)) }.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(iconOf(s), null, Modifier.size(20.dp), tint = Lk.muted)
            Spacer(Modifier.width(16.dp))
            Text(t(s.title), style = Lk.sansStyle(16.sp, FontWeight.Medium), modifier = Modifier.weight(1f))
            Icon(Lucide.ChevronRight, null, Modifier.size(18.dp), tint = Lk.muted)
        }
    }
    SectionLabel(t("About"), Modifier.padding(top = 20.dp))
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(t("Version"), style = Lk.sansStyle(15.sp), modifier = Modifier.weight(1f))
        // The build number is the version's last part (1.0.6).
        Text(BuildConfig.VERSION_NAME, style = Lk.monoStyle(13.sp, Lk.text))
    }
}

/** A choice among a few (radio list): the chosen one in the accent colour with a check (Video Player ChoiceRow). */
@Composable
private fun ChoiceRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = Lk.sansStyle(15.sp, color = if (selected) Lk.accent else Lk.text), modifier = Modifier.weight(1f))
        if (selected) Icon(Lucide.Check, null, Modifier.size(18.dp), tint = Lk.accent)
    }
}

/** Russian or English; the first start picks the system's language (Prefs). The names stay in their own language. */
@Composable
private fun LanguageSettings() {
    Spacer(Modifier.height(4.dp))
    ChoiceRow("Русский", Prefs.language == "ru") { Prefs.saveLanguage("ru") }
    ChoiceRow("English", Prefs.language == "en") { Prefs.saveLanguage("en") }
}

/** The accent colour, as Video Player's Settings → Внешний вид. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookSettings() {
    SectionLabel(t("Accent color"), Modifier.padding(top = 8.dp))
    FlowRow(
        Modifier.padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Lk.accents.forEachIndexed { i, c ->
            val selected = Prefs.accent == i
            Box(
                Modifier
                    .size(44.dp)
                    .then(if (selected) Modifier.border(2.dp, Lk.text, CircleShape) else Modifier)
                    .padding(5.dp)
                    .background(c.value, CircleShape)
                    .clickable { Prefs.saveAccent(i) },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Icon(Lucide.Check, null, Modifier.size(18.dp), tint = Lk.onAccent)
            }
        }
    }
    Text(
        t(Lk.accents.getOrElse(Prefs.accent) { Lk.accents[0] }.name), style = Lk.sansStyle(13.sp, color = Lk.muted),
        modifier = Modifier.padding(16.dp),
    )
}

/**
 * Own categories (task, part 4), by extension or by folder: section label, hint, flat rows, outlined "+" pills
 * (Video Player's library folders).
 */
@Composable
private fun CategorySettings() {
    var byExtension by rememberSaveable { mutableStateOf(false) }
    // The folder just picked, waiting for its name.
    var folder by rememberSaveable { mutableStateOf<String?>(null) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val path = Perms.treeToPath(uri)
        if (path == null) problem = t("This folder can’t be picked: it isn’t on the phone’s storage or card.") else { problem = null; folder = path }
    }
    SectionLabel(t("Own categories"), Modifier.padding(top = 8.dp))
    Hint(t("They show up in the list of categories on the main page. A category by extension gathers the files with those extensions, a category by folder — every file in the folder. A file can be in several categories."))
    val customs = Prefs.customs
    if (customs.isEmpty()) Text(t("No own categories"), style = Lk.sansStyle(14.sp, color = Lk.muted), modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
    customs.forEach { CustomRow(it) }
    problem?.let { Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { ErrorBox(it) } }
    Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AddButton(t("By extension")) { byExtension = true }
        AddButton(t("By folder")) { pick.launch(null) }
    }
    if (byExtension) ExtensionDialog { byExtension = false }
    folder?.let { path -> FolderDialog(path) { folder = null } }
}

/**
 * A category row, as Video Player's library folder rows: the name, the folder or extensions in DM Mono, a cross.
 * A tap on the row — rename it (the user's request, 2026-12-08).
 */
@Composable
private fun CustomRow(c: CustomCategory) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    if (renaming) RenameDialog(c) { renaming = false }
    Row(Modifier.fillMaxWidth().clickable { renaming = true }.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (c.byFolder) Lucide.Folder else Lucide.Tag, null, Modifier.size(20.dp), tint = Lk.muted)
        Column(Modifier.weight(1f).padding(start = 16.dp, top = 8.dp, bottom = 8.dp)) {
            Text(c.name, style = Lk.sansStyle(15.sp, FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                c.folder?.removePrefix("/storage/emulated/0")?.ifEmpty { "/" } ?: c.extensions.joinToString(", ") { ".$it" },
                style = Lk.monoStyle(12.sp, Lk.muted), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        IconBtn(Lucide.X, { Prefs.remove(c.id) }, tint = Lk.muted, size = 18.dp)
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = Lk.label(), modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
}

/** A category by extension: a dot before the field, the hint "jpg, iso, mp4"; the name is required. */
@Composable
private fun ExtensionDialog(onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var exts by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    ConfirmDialog(t("Category by extension"), onClose) {
        FieldLabel(t("Name"))
        LkTextField(name, { name = it; error = null }, placeholder = t("For example, Disc images"))
        FieldLabel(t("Extensions"))
        LkTextField(exts, { exts = it; error = null }, placeholder = "jpg, iso, mp4", prefix = ".")
        Text(t("Several extensions — separated by commas."), style = Lk.sansStyle(12.sp, color = Lk.muted), modifier = Modifier.padding(top = 8.dp))
        error?.let { Box(Modifier.padding(top = 8.dp)) { ErrorBox(it) } }
        DialogButtons(t("Add"), onClose) {
            val list = CustomCategory.parseExtensions(exts)
            when {
                name.isBlank() -> error = t("Enter the category’s name")
                list.isEmpty() -> error = t("Enter at least one extension")
                else -> { Prefs.addByExtensions(name, list); onClose() }
            }
        }
    }
}

/** A category by folder: the picked folder is shown; the name is required (the folder's name to start with). */
@Composable
private fun FolderDialog(path: String, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(path.substringAfterLast('/')) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    ConfirmDialog(t("Category by folder"), onClose) {
        FieldLabel(t("Folder"))
        Text(path.removePrefix("/storage/emulated/0").ifEmpty { "/" }, style = Lk.monoStyle(13.sp, Lk.text))
        FieldLabel(t("Name"))
        LkTextField(name, { name = it; error = null }, placeholder = t("Category name"))
        error?.let { Box(Modifier.padding(top = 8.dp)) { ErrorBox(it) } }
        DialogButtons(t("Add"), onClose) {
            if (name.isBlank()) error = t("Enter the category’s name")
            else { Prefs.addByFolder(name, path); onClose() }
        }
    }
}

/** A new name for an own category; the files in it stay the same. */
@Composable
private fun RenameDialog(c: CustomCategory, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(c.name) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    ConfirmDialog(t("Rename the category"), onClose) {
        FieldLabel(t("Name"))
        LkTextField(name, { name = it; error = null }, placeholder = t("Category name"))
        error?.let { Box(Modifier.padding(top = 8.dp)) { ErrorBox(it) } }
        DialogButtons(t("Save"), onClose) {
            if (name.isBlank()) error = t("Enter the category’s name")
            else { Prefs.rename(c.id, name); onClose() }
        }
    }
}

/**
 * Excluded folders (the user's request, 2026-12-08): their files are not shown on the main page's tiles and their
 * pages — installer files, biggest files, duplicates, trash; the categories still count and list them.
 */
@Composable
private fun ExclusionSettings() {
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val path = Perms.treeToPath(uri)
        if (path == null) problem = t("This folder can’t be picked: it isn’t on the phone’s storage or card.") else { problem = null; Prefs.addExcluded(path) }
    }
    SectionLabel(t("Excluded folders"), Modifier.padding(top = 8.dp))
    Hint(t("Files from these folders are not shown on the main page: in installer files, biggest files, duplicates and the trash. The categories still count them."))
    val list = Prefs.excluded
    if (list.isEmpty()) Text(t("No excluded folders"), style = Lk.sansStyle(14.sp, color = Lk.muted), modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
    list.forEach { folder ->
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.Folder, null, Modifier.size(20.dp), tint = Lk.muted)
            Column(Modifier.weight(1f).padding(start = 16.dp, top = 8.dp, bottom = 8.dp)) {
                Text(folder.substringAfterLast('/'), style = Lk.sansStyle(15.sp, FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(folder.removePrefix("/storage/emulated/0").ifEmpty { "/" }, style = Lk.monoStyle(12.sp, Lk.muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            IconBtn(Lucide.X, { Prefs.removeExcluded(folder) }, tint = Lk.muted, size = 18.dp)
        }
    }
    problem?.let { Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { ErrorBox(it) } }
    Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        AddButton(t("Add a folder")) { pick.launch(null) }
    }
}
