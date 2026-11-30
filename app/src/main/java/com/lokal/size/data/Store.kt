package com.lokal.size.data

import android.content.Context
import android.media.MediaScannerConnection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lokal.size.SizeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Everything the screens show, as Compose state: storage totals, the scanned files sorted out by category, the apps.
 * Refreshed when the app comes back (onResume: back from the system's app page or uninstall dialog) and after a
 * delete inside the app (task, parts 3 and 6).
 */
object Store {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val context: Context get() = SizeApp.instance

    var storage by mutableStateOf<StorageNumbers?>(null)
        private set
    /** Null until the first scan ends. */
    var files by mutableStateOf<List<FileEntry>?>(null)
        private set
    var analysis by mutableStateOf<Analysis?>(null)
        private set
    var scanning by mutableStateOf(false)
        private set
    /** Files found so far by the running scan. */
    var scannedCount by mutableIntStateOf(0)
        private set
    /** Null until the first load ends. */
    var apps by mutableStateOf<List<AppInfo>?>(null)
        private set

    private var lastScan = 0L
    private var scanJob: Job? = null
    private var appsJob: Job? = null
    private var analyzeJob: Job? = null

    /** Files are scanned again on return to the app when the last scan is older than this. */
    private const val RESCAN_AFTER_MS = 60_000L

    /** The app is on the screen with both permissions: whatever is old is read again. */
    fun onResume() {
        if (!Perms.allGranted) return
        refreshStorage()
        // The system updates an app's cache size a little later than its page shows "0": read the apps again twice.
        refreshApps(retry = apps != null)
        if (files == null || System.currentTimeMillis() - lastScan > RESCAN_AFTER_MS) rescan()
    }

    fun refreshAll() {
        refreshStorage()
        refreshApps(retry = false)
        rescan()
    }

    fun refreshStorage() {
        scope.launch { storage = withContext(Dispatchers.IO) { Scanner.storage(context) } }
    }

    fun refreshApps(retry: Boolean) {
        appsJob?.cancel()
        appsJob = scope.launch {
            apps = withContext(Dispatchers.IO) { AppStats.load(context) }
            if (retry) {
                for (wait in longArrayOf(1_500, 4_000)) {
                    delay(wait)
                    apps = withContext(Dispatchers.IO) { AppStats.load(context) }
                    storage = withContext(Dispatchers.IO) { Scanner.storage(context) }
                }
            }
        }
    }

    fun rescan() {
        if (scanJob?.isActive == true) return
        scanJob = scope.launch {
            scanning = true
            scannedCount = 0
            try {
                val found = withContext(Dispatchers.IO) { Scanner.scan { n -> scope.launch { scannedCount = n } } }
                lastScan = System.currentTimeMillis()
                applyFiles(found)
            } finally {
                scanning = false
            }
        }
    }

    fun onCustomsChanged() {
        files?.let { applyFiles(it) }
    }

    private fun applyFiles(list: List<FileEntry>) {
        files = list
        analyzeJob?.cancel()
        val customs = Prefs.customs
        analyzeJob = scope.launch {
            analysis = withContext(Dispatchers.Default) { Analyzer.analyze(list, customs, Scanner.downloadsDir) }
        }
    }

    /** All third-party apps with their data: the "Приложения" category and row. */
    val appsBytes: Long get() = apps?.sumOf { it.size } ?: 0L

    /** "Реальное распределение" once storage, files and apps are known. */
    fun distribution(): List<DistRow>? {
        val s = storage ?: return null
        val a = analysis ?: return null
        if (apps == null) return null
        return Analyzer.distribution(a.fileRows, appsBytes, s.used)
    }

    /**
     * Deletes [list] from the disk for good (task, part 5) and takes them out of every list at once.
     * → how many could not be deleted.
     */
    suspend fun delete(list: List<FileEntry>): Int {
        val deleted = withContext(Dispatchers.IO) {
            val gone = list.filter { f -> val file = File(f.path); file.delete() || !file.exists() }.map { it.path }
            // The media library forgets them too (galleries, players).
            if (gone.isNotEmpty()) runCatching { MediaScannerConnection.scanFile(context, gone.toTypedArray(), null, null) }
            gone.toHashSet()
        }
        files?.let { current -> applyFiles(current.filterNot { it.path in deleted }) }
        refreshStorage()
        return list.size - deleted.size
    }
}
