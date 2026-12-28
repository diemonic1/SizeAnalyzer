package com.lokal.discat.data

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat

/**
 * The two permissions the app needs (task, part 6): "all files access" (MANAGE_EXTERNAL_STORAGE) and "usage access"
 * (PACKAGE_USAGE_STATS). Both are switched on by the user on system screens; [refresh] reads them again (onResume).
 */
object Perms {
    var files by mutableStateOf(false)
        private set
    var usage by mutableStateOf(false)
        private set

    val allGranted: Boolean get() = files && usage

    /** The demo build (src/demo) shows invented data and needs no permissions. */
    fun assumeGranted() {
        files = true
        usage = true
    }

    fun refresh(context: Context) {
        files = filesGranted(context)
        usage = usageGranted(context)
    }

    fun filesGranted(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    fun usageGranted(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        val mode = if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        else ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
        } else mode == AppOpsManager.MODE_ALLOWED
    }

    /** Android 8–10 ask for the storage permissions in a dialog (11+ has the "all files access" screen instead). */
    val legacyPermissions = arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)

    fun openFilesSettings(context: Context) {
        if (Build.VERSION.SDK_INT < 30) return
        val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
        runCatching { context.startActivity(intent) }
            .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) } }
    }

    fun openUsageSettings(context: Context) {
        // Some phones open this app's switch straight away with the package; others only know the list.
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${context.packageName}"))
        runCatching { context.startActivity(intent) }
            .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } }
    }

    /** A folder picked in the system picker → its file path (Video Player Setup.treeIdToPath), or null. */
    fun treeToPath(uri: Uri): String? {
        val id = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return null
        if (':' !in id) return null
        val volume = id.substringBefore(':')
        val rel = id.substringAfter(':').trim('/')
        val base = when {
            volume.equals("primary", ignoreCase = true) -> Environment.getExternalStorageDirectory().path.trimEnd('/')
            VOLUME_ID.matches(volume) -> "/storage/$volume"
            else -> return null
        }
        return if (rel.isEmpty()) base else "$base/$rel"
    }

    private val VOLUME_ID = Regex("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}|[0-9A-Fa-f]{8,}")
}
