package com.lokal.discat.data

import android.content.Context
import android.media.MediaScannerConnection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lokal.discat.DiscatApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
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
    private val context: Context get() = DiscatApp.instance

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
    /** Null until the first search for duplicates ends; the last one stays while a new one runs. */
    var duplicates by mutableStateOf<DupReport?>(null)
        private set
    /** Non-null while duplicates are searched. */
    var dupProgress by mutableStateOf<DupProgress?>(null)
        private set

    /** Invented data is on the screens (the demo build, src/demo): the phone is never read. */
    private var invented = false

    private var lastScan = 0L
    private var scanJob: Job? = null
    private var appsJob: Job? = null
    private var analyzeJob: Job? = null
    private var dupJob: Job? = null

    /** Files are scanned again on return to the app when the last scan is older than this. */
    private const val RESCAN_AFTER_MS = 60_000L

    /** The app is on the screen with both permissions: whatever is old is read again. */
    fun onResume() {
        if (invented || !Perms.allGranted) return
        refreshStorage()
        // The system updates an app's cache size a little later than its page shows "0": read the apps again twice.
        refreshApps(retry = apps != null)
        if (files == null || System.currentTimeMillis() - lastScan > RESCAN_AFTER_MS) rescan()
    }

    /** Shows ready data instead of the phone's own: the README screenshots (src/demo). */
    fun showInvented(storage: StorageNumbers, files: List<FileEntry>, apps: List<AppInfo>, duplicates: DupReport) {
        invented = true
        this.storage = storage
        this.files = files
        this.apps = apps
        this.duplicates = duplicates
        analysis = Analyzer.analyze(files, Prefs.customs, Scanner.downloadsDir)
    }

    fun refreshAll() {
        if (invented) return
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
                val found = withContext(Dispatchers.IO) { Scanner.scan(Scanner.addedDates(context)) { n -> scope.launch { scannedCount = n } } }
                lastScan = System.currentTimeMillis()
                applyFiles(found)
                findDuplicates(found)
                // All files and the storage are fresh: a card of the history (once a minute at most), with the
                // categories once the files are sorted out and the apps are read.
                val st = withContext(Dispatchers.IO) { Scanner.storage(context) }
                storage = st
                val analyzing = analyzeJob
                scope.launch {
                    analyzing?.join()
                    snapshotFlow { apps }.first { it != null }
                    categorySizes()?.let { History.record(st, it) }
                }
            } finally {
                scanning = false
            }
        }
    }

    /** Duplicates are searched after every scan of all files (the hashes are cached, so it is quick the next time). */
    private fun findDuplicates(list: List<FileEntry>) {
        dupJob?.cancel()
        dupJob = scope.launch {
            dupProgress = DupProgress(1, 0, 0)
            try {
                duplicates = withContext(Dispatchers.Default) {
                    DuplicateFinder.find(context, list) { p -> scope.launch { if (dupJob?.isActive == true) dupProgress = p } }
                }
            } finally {
                if (dupJob == coroutineContext[Job]) dupProgress = null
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

    /** Every category's size, as the main page's "Категории" shows it, once files, apps and storage are known. */
    fun categorySizes(): List<CatSize>? {
        val a = analysis ?: return null
        val dist = distribution() ?: return null
        val std = Builtin.entries.map { b ->
            CatSize.std(b, when (b) {
                Builtin.APPS -> appsBytes
                Builtin.SYSTEM -> dist.firstOrNull { it.kind == DistKind.SYSTEM }?.bytes ?: 0L
                else -> a.bytes(CategoryKey.Std(b))
            })
        }
        return std + Prefs.customs.map { CatSize.custom(it, a.bytes(CategoryKey.Custom(it.id))) }
    }

    /** Lists of the main page's tiles without the excluded folders' files (cached per list). */
    private val visibleCache = java.util.IdentityHashMap<List<FileEntry>, List<FileEntry>>()
    private var visibleFor: List<String>? = null

    fun visible(list: List<FileEntry>): List<FileEntry> {
        val ex = Prefs.excluded
        if (ex.isEmpty()) return list
        if (visibleFor !== ex || visibleCache.size > 16) { visibleCache.clear(); visibleFor = ex }
        return visibleCache.getOrPut(list) { Exclusions.filter(list, ex) }
    }

    /** The duplicates without the excluded folders' files. */
    val visibleDuplicates: DupReport? get() {
        val d = duplicates ?: return null
        val ex = Prefs.excluded
        val c = dupCache
        if (c != null && c.first === d && c.second === ex) return c.third
        return Exclusions.filter(d, ex).also { dupCache = Triple(d, ex, it) }
    }
    private var dupCache: Triple<DupReport, List<String>, DupReport>? = null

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
        duplicates = duplicates?.without(deleted)
        refreshStorage()
        return list.size - deleted.size
    }
}
