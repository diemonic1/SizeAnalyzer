package com.lokal.discat.ui

import com.lokal.discat.i18n.t
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.lokal.discat.data.FileEntry
import java.io.File

/** What the app asks other apps and the system to do. */
object SystemActions {
    /** Opens [file] in the default app for its type (task, part 5). */
    fun openFile(context: Context, file: FileEntry) {
        val f = File(file.path)
        val uri = runCatching { FileProvider.getUriForFile(context, "${context.packageName}.files", f) }.getOrNull()
            ?: return toast(t("Could not open the file"))
        val type = when (file.ext) {
            "apk" -> "application/vnd.android.package-archive"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.ext) ?: "*/*"
        }
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            toast(t("No app to open this file"))
        } catch (_: SecurityException) {
            toast(t("Could not open the file"))
        }
    }

    fun canLaunch(context: Context, pkg: String): Boolean = context.packageManager.getLaunchIntentForPackage(pkg) != null

    /** Starts the app from its launcher screen. */
    fun launch(context: Context, pkg: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?: return toast(t("Could not open the app"))
        runCatching { context.startActivity(intent) }.onFailure { toast(t("Could not open the app")) }
    }

    /**
     * The trash of Samsung's My Files, opened as its own "add to home screen" shortcut does (found in My Files
     * 15.6, TrashShortcutHelper: storage analysis sub-list, asType 3 = trash, domainType 0 = the phone).
     */
    private fun samsungTrashIntent() = Intent(MYFILES_TRASH_ACTION).setPackage(MYFILES)
        .putExtra("domainType", 0).putExtra("asType", 3).putExtra("IsShortcutOfTrash", true)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

    fun canOpenSamsungTrash(context: Context): Boolean = samsungTrashIntent().resolveActivity(context.packageManager) != null

    fun openSamsungTrash(context: Context) {
        runCatching { context.startActivity(samsungTrashIntent()) }.onFailure { toast(t("Could not open the trash of My Files")) }
    }

    private const val MYFILES = "com.sec.android.app.myfiles"
    private const val MYFILES_TRASH_ACTION = "com.sec.android.app.myfiles.VIEW_ANALYZE_STORAGE_SUB_LIST"

    /** The system "Удалить приложение?" dialog. */
    fun uninstall(context: Context, pkg: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))) }
            .onFailure { toast(t("Could not open the uninstall dialog")) }
    }

    /** The system page of the app: the user clears the cache there ("Хранилище" → "Очистить кеш", task, part 3). */
    fun appSettings(context: Context, pkg: String) {
        runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))) }
            .onFailure { toast(t("Could not open the app page")) }
    }
}
